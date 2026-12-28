package com.custiva.hub.identity.domain;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import com.custiva.hub.identity.domain.OtpRejectedException.Reason;
import com.custiva.hub.shared.domain.ConflictException;
import com.custiva.hub.shared.domain.NotFoundException;

/** Aggregate root: proof that someone controls a phone. Only a hash of the code is kept. */
public class OtpChallenge {

	public static final int CODE_LENGTH = 4;

	public static final int MAX_ATTEMPTS = 2;

	public static final Duration VALIDITY = Duration.ofMinutes(10);

	public enum Purpose {

		SIGN_IN, SIGN_UP

	}

	private final UUID id;

	private final EgyptianMobile phone;

	private final Purpose purpose;

	private final String acceptedTermsVersion;

	private final String privacyVersion;

	private OtpChannel channel;

	private String codeHash;

	private int attemptsRemaining;

	private Instant expiresAt;

	private Instant resendAvailableAt;

	private boolean consumed;

	/** Rebuilds saved state. For repositories only. */
	public OtpChallenge(UUID id, EgyptianMobile phone, Purpose purpose, String acceptedTermsVersion, String privacyVersion,
			OtpChannel channel, String codeHash, int attemptsRemaining, Instant expiresAt, Instant resendAvailableAt,
			boolean consumed) {
		this.id = Objects.requireNonNull(id);
		this.phone = Objects.requireNonNull(phone);
		this.purpose = Objects.requireNonNull(purpose);
		this.acceptedTermsVersion = acceptedTermsVersion;
		this.privacyVersion = privacyVersion;
		this.channel = channel;
		this.codeHash = codeHash;
		this.attemptsRemaining = attemptsRemaining;
		this.expiresAt = expiresAt;
		this.resendAvailableAt = resendAvailableAt;
		this.consumed = consumed;
	}

	/** The first code always goes by SMS. {@code acceptedTermsVersion} is null for sign-in. */
	public static OtpChallenge issue(EgyptianMobile phone, Purpose purpose, String acceptedTermsVersion, String privacyVersion,
			String codeHash, Instant now, Duration resendCooldown) {
		return new OtpChallenge(UUID.randomUUID(), phone, purpose, acceptedTermsVersion, privacyVersion, OtpChannel.SMS, codeHash,
				MAX_ATTEMPTS, now.plus(VALIDITY), now.plus(resendCooldown), false);
	}

	/** Replaces the code. Works on expired and exhausted challenges too. */
	public void reissue(OtpChannel newChannel, String newCodeHash, Instant now, Duration resendCooldown) {
		requireNotConsumed();
		if (newChannel == OtpChannel.VOICE && !voiceCallAvailable(now)) {
			throw new ConflictException("VOICE_CALL_NOT_AVAILABLE", "A voice call is not available yet.");
		}
		channel = newChannel;
		codeHash = newCodeHash;
		attemptsRemaining = MAX_ATTEMPTS;
		expiresAt = now.plus(VALIDITY);
		resendAvailableAt = now.plus(resendCooldown);
	}

	/** Uses the challenge up on success. A wrong code costs one try, which must be saved even though this throws. */
	public void verify(String candidateHash, Instant now) {
		requireNotConsumed();
		if (isExpired(now)) {
			throw rejected(Reason.OTP_EXPIRED, now);
		}
		if (attemptsRemaining == 0) {
			throw rejected(Reason.OTP_ATTEMPTS_EXHAUSTED, now);
		}
		if (!codeHash.equals(candidateHash)) {
			attemptsRemaining--;
			throw rejected(Reason.OTP_INCORRECT, now);
		}
		consumed = true;
	}

	/** Offered once the tries run out or the code expires. */
	public boolean voiceCallAvailable(Instant now) {
		return attemptsRemaining == 0 || isExpired(now);
	}

	private boolean isExpired(Instant now) {
		return !now.isBefore(expiresAt);
	}

	private void requireNotConsumed() {
		if (consumed) {
			throw notFound();
		}
	}

	public static NotFoundException notFound() {
		return new NotFoundException("OTP_CHALLENGE_NOT_FOUND", "Ask for a new code.");
	}

	private OtpRejectedException rejected(Reason reason, Instant now) {
		return new OtpRejectedException(reason, isExpired(now) ? 0 : attemptsRemaining, voiceCallAvailable(now));
	}

	public UUID id() {
		return id;
	}

	public EgyptianMobile phone() {
		return phone;
	}

	public Purpose purpose() {
		return purpose;
	}

	public String privacyVersion() {
		return privacyVersion;
	}

	public String acceptedTermsVersion() {
		return acceptedTermsVersion;
	}

	public OtpChannel channel() {
		return channel;
	}

	public String codeHash() {
		return codeHash;
	}

	public int attemptsRemaining() {
		return attemptsRemaining;
	}

	public Instant expiresAt() {
		return expiresAt;
	}

	public Instant resendAvailableAt() {
		return resendAvailableAt;
	}

	public boolean consumed() {
		return consumed;
	}

}
