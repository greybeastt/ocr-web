package com.custiva.hub.identity.application;

import java.nio.charset.StandardCharsets;
import java.time.Clock;

import com.custiva.hub.identity.domain.Account;
import com.custiva.hub.identity.domain.AccountRepository;
import com.custiva.hub.identity.domain.EmailAddress;
import com.custiva.hub.shared.domain.ConflictException;
import com.custiva.hub.shared.domain.InvalidFieldException;
import com.custiva.hub.shared.domain.UnauthorizedException;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Email and password, for private test accounts. Before public use, add email verification, password reset
 * and a limit on wrong passwords.
 */
@Service
public class PasswordSignInService {

	/** BCrypt cannot hash more. */
	private static final int MAX_PASSWORD_BYTES = 72;

	private final AccountRepository accounts;

	private final PasswordEncoder passwords;

	private final SessionService sessions;

	private final Clock clock;

	PasswordSignInService(AccountRepository accounts, PasswordEncoder passwords, SessionService sessions,
			Clock clock) {
		this.accounts = accounts;
		this.passwords = passwords;
		this.sessions = sessions;
		this.clock = clock;
	}

	@Transactional
	public SignedIn signUp(EmailAddress email, String password) {
		if (password.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
			throw new InvalidFieldException("password", "INVALID", "Choose a shorter password.");
		}
		if (accounts.findPasswordAccount(email).isPresent()) {
			throw new ConflictException("EMAIL_TAKEN", "An account already uses this email. Sign in instead.");
		}
		Account account = Account.withPassword(email, passwords.encode(password), clock.instant());
		accounts.add(account);
		return new SignedIn(account, true, sessions.open(account.id()));
	}

	@Transactional
	public SignedIn signIn(EmailAddress email, String password) {
		Account account = accounts.findPasswordAccount(email)
			.filter(found -> passwords.matches(password, found.passwordHash()))
			.orElseThrow(() -> new UnauthorizedException("INVALID_CREDENTIALS", "The email or password is not right."));
		return new SignedIn(account, false, sessions.open(account.id()));
	}

}
