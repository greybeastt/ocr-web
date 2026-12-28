package com.custiva.hub.identity.application;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.custiva.hub.identity.domain.Account;
import com.custiva.hub.identity.domain.AccountRepository;
import com.custiva.hub.identity.domain.EgyptianMobile;
import com.custiva.hub.identity.domain.OtpChallenge;
import com.custiva.hub.identity.domain.OtpChallenge.Purpose;
import com.custiva.hub.identity.domain.OtpChallengeRepository;
import com.custiva.hub.identity.domain.OtpChannel;
import com.custiva.hub.legal.TermsConsent;
import com.custiva.hub.shared.domain.DomainException;
import com.custiva.hub.shared.domain.NotFoundException;
import com.custiva.hub.shared.domain.RateLimitedException;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Phone sign-in and sign-up. */
@Service
public class OtpService {

	private static final Duration LIMIT_WINDOW = Duration.ofHours(1);

	private final OtpChallengeRepository challenges;

	private final AccountRepository accounts;

	private final OtpCodes codes;

	private final OtpSender sender;

	private final OtpSendLog sendLog;

	private final TermsConsent terms;

	private final SessionService sessions;

	private final IdentityProperties properties;

	private final Clock clock;

	OtpService(OtpChallengeRepository challenges, AccountRepository accounts, OtpCodes codes, OtpSender sender,
			OtpSendLog sendLog, TermsConsent terms, SessionService sessions, IdentityProperties properties,
			Clock clock) {
		this.challenges = challenges;
		this.accounts = accounts;
		this.codes = codes;
		this.sender = sender;
		this.sendLog = sendLog;
		this.terms = terms;
		this.sessions = sessions;
		this.properties = properties;
		this.clock = clock;
	}

	/** Does not reveal whether the phone has an account. */
	@Transactional
	public OtpChallenge requestSignIn(EgyptianMobile phone) {
		return request(phone, Purpose.SIGN_IN, null, null);
	}

	@Transactional
	public OtpChallenge requestSignUp(EgyptianMobile phone, String acceptedTermsVersion, String privacyVersion) {
		terms.requireCurrent(acceptedTermsVersion);
		terms.requirePrivacy(privacyVersion);
		return request(phone, Purpose.SIGN_UP, acceptedTermsVersion, privacyVersion);
	}

	private OtpChallenge request(EgyptianMobile phone, Purpose purpose, String acceptedTermsVersion, String privacyVersion) {
		Instant now = clock.instant();
		String code = codes.generate();
		OtpChallenge challenge = OtpChallenge.issue(phone, purpose, acceptedTermsVersion, privacyVersion, codes.hash(code), now,
				properties.otpResendCooldown());
		send(challenge, code, now);
		return challenge;
	}

	@Transactional
	public OtpChallenge resend(UUID challengeId, OtpChannel channel) {
		Instant now = clock.instant();
		OtpChallenge challenge = challenges.findForUpdate(challengeId).orElseThrow(OtpChallenge::notFound);
		String code = codes.generate();
		challenge.reissue(channel, codes.hash(code), now, properties.otpResendCooldown());
		send(challenge, code, now);
		return challenge;
	}

	/** Every {@link DomainException} commits: a wrong code must cost a try, and a right one must not work twice. */
	@Transactional(noRollbackFor = DomainException.class)
	public SignedIn verify(UUID challengeId, String code) {
		OtpChallenge challenge = challenges.findForUpdate(challengeId).orElseThrow(OtpChallenge::notFound);
		try {
			challenge.verify(codes.hash(code), clock.instant());
		}
		finally {
			challenges.save(challenge);
		}
		Optional<Account> existing = accounts.findByPhone(challenge.phone());
		if (existing.isEmpty() && challenge.purpose() == Purpose.SIGN_IN) {
			throw new NotFoundException("ACCOUNT_NOT_FOUND", "No account uses this phone number.");
		}
		if (challenge.purpose() == Purpose.SIGN_UP) {
			terms.requireCurrent(challenge.acceptedTermsVersion());
			terms.requirePrivacy(challenge.privacyVersion());
		}
		Account account = existing.orElseGet(() -> register(challenge.phone()));
		if (challenge.purpose() == Purpose.SIGN_UP) {
			terms.record(account.id(), challenge.acceptedTermsVersion());
			terms.acknowledgePrivacy(account.id(), challenge.privacyVersion());
		}
		return new SignedIn(account, existing.isEmpty(), sessions.open(account.id()));
	}

	private Account register(EgyptianMobile phone) {
		Account account = Account.withPhone(phone, clock.instant());
		accounts.add(account);
		return account;
	}

	/** Sends last, so a database failure never leaves the user with a code that does not work. */
	private void send(OtpChallenge challenge, String code, Instant now) {
		enforceLimits(challenge.phone(), now);
		sendLog.record(challenge.phone(), now);
		challenges.save(challenge);
		sender.send(challenge.phone(), challenge.channel(), code);
	}

	private void enforceLimits(EgyptianMobile phone, Instant now) {
		List<Instant> recent = sendLog.lockAndFindSince(phone, now.minus(LIMIT_WINDOW));
		if (recent.isEmpty()) {
			return;
		}
		Instant allowedAt = recent.getFirst().plus(properties.otpResendCooldown());
		if (recent.size() >= properties.otpMaxSendsPerHour()) {
			Instant windowFrees = recent.get(properties.otpMaxSendsPerHour() - 1).plus(LIMIT_WINDOW);
			allowedAt = windowFrees.isAfter(allowedAt) ? windowFrees : allowedAt;
		}
		if (now.isBefore(allowedAt)) {
			throw new RateLimitedException(Duration.between(now, allowedAt));
		}
	}

}
