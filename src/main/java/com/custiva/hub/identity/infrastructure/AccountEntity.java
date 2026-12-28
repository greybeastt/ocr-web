package com.custiva.hub.identity.infrastructure;

import java.time.Instant;
import java.util.UUID;

import com.custiva.hub.identity.domain.Account;
import com.custiva.hub.identity.domain.EgyptianMobile;
import com.custiva.hub.shared.domain.SellerId;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity
@Table(name = "account")
class AccountEntity {

	@Id
	private UUID id;

	private String phone;

	private String googleSubject;

	private String email;

	private String passwordHash;

	private Instant createdAt;

	@Version
	private Integer version;

	protected AccountEntity() {
	}

	AccountEntity(Account account) {
		id = account.id().value();
		phone = account.phone() == null ? null : account.phone().value();
		googleSubject = account.googleSubject();
		email = account.email();
		passwordHash = account.passwordHash();
		createdAt = account.createdAt();
	}

	Account toDomain() {
		return new Account(new SellerId(id), phone == null ? null : new EgyptianMobile(phone), googleSubject, email,
				passwordHash, createdAt);
	}

}
