package com.custiva.hub.identity.infrastructure;

import java.util.Optional;
import java.util.UUID;

import com.custiva.hub.identity.domain.Account;
import com.custiva.hub.identity.domain.AccountRepository;
import com.custiva.hub.identity.domain.EgyptianMobile;
import com.custiva.hub.identity.domain.EmailAddress;

import org.springframework.stereotype.Repository;

@Repository
class JpaAccountRepository implements AccountRepository {

	private final AccountEntities entities;

	JpaAccountRepository(AccountEntities entities) {
		this.entities = entities;
	}

	@Override
	public Optional<Account> findByPhone(EgyptianMobile phone) {
		return entities.findByPhone(phone.value()).map(AccountEntity::toDomain);
	}

	@Override
	public Optional<Account> findByGoogleSubject(String subject) {
		return entities.findByGoogleSubject(subject).map(AccountEntity::toDomain);
	}

	@Override
	public Optional<Account> findPasswordAccount(EmailAddress email) {
		return entities.findByEmailAndPasswordHashIsNotNull(email.value()).map(AccountEntity::toDomain);
	}

	@Override
	public void add(Account account) {
		entities.save(new AccountEntity(account));
	}

}
