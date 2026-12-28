package com.custiva.hub.identity.domain;

import java.util.Optional;

public interface AccountRepository {

	Optional<Account> findByPhone(EgyptianMobile phone);

	Optional<Account> findByGoogleSubject(String subject);

	/** Ignores Google accounts with the same email. */
	Optional<Account> findPasswordAccount(EmailAddress email);

	void add(Account account);

}
