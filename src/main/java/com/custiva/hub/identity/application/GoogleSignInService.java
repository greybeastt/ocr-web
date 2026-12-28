package com.custiva.hub.identity.application;

import java.time.Clock;
import java.util.Optional;

import com.custiva.hub.identity.application.GoogleTokenVerifier.GoogleUser;
import com.custiva.hub.identity.domain.Account;
import com.custiva.hub.identity.domain.AccountRepository;
import com.custiva.hub.shared.domain.UnauthorizedException;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class GoogleSignInService {

	private final GoogleTokenVerifier verifier;

	private final AccountRepository accounts;

	private final SessionService sessions;

	private final Clock clock;

	GoogleSignInService(GoogleTokenVerifier verifier, AccountRepository accounts, SessionService sessions,
			Clock clock) {
		this.verifier = verifier;
		this.accounts = accounts;
		this.sessions = sessions;
		this.clock = clock;
	}

	@Transactional
	public SignedIn signIn(String idToken) {
		GoogleUser user = verifier.verify(idToken)
			.orElseThrow(() -> new UnauthorizedException("GOOGLE_TOKEN_INVALID", "Google sign-in failed. Try again."));
		Optional<Account> existing = accounts.findByGoogleSubject(user.subject());
		Account account = existing.orElseGet(() -> {
			Account created = Account.withGoogle(user.subject(), user.email(), clock.instant());
			accounts.add(created);
			return created;
		});
		return new SignedIn(account, existing.isEmpty(), sessions.open(account.id()));
	}

}
