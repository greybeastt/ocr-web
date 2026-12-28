package com.custiva.hub.identity.domain;

import java.time.Instant;

import com.custiva.hub.shared.domain.SellerId;

/**
 * Aggregate root: who can sign in. Has at least one of a phone, a Google subject, or an email with a password.
 *
 * @param phone null for Google and password accounts
 * @param googleSubject null unless created with Google
 * @param email from Google or the password sign-up; null for phone accounts
 * @param passwordHash null unless created with a password
 */
public record Account(SellerId id, EgyptianMobile phone, String googleSubject, String email, String passwordHash,
		Instant createdAt) {

	public Account {
		if (phone == null && googleSubject == null && (email == null || passwordHash == null)) {
			throw new IllegalArgumentException("An account needs a phone, a Google subject, or an email and password");
		}
	}

	public static Account withPhone(EgyptianMobile phone, Instant now) {
		return new Account(SellerId.newId(), phone, null, null, null, now);
	}

	public static Account withGoogle(String subject, String email, Instant now) {
		return new Account(SellerId.newId(), null, subject, email, null, now);
	}

	public static Account withPassword(EmailAddress email, String passwordHash, Instant now) {
		return new Account(SellerId.newId(), null, null, email.value(), passwordHash, now);
	}

}
