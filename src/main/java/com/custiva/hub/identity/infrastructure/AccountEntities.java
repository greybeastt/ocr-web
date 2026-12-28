package com.custiva.hub.identity.infrastructure;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

interface AccountEntities extends JpaRepository<AccountEntity, UUID> {

	Optional<AccountEntity> findByPhone(String phone);

	Optional<AccountEntity> findByGoogleSubject(String googleSubject);

	Optional<AccountEntity> findByEmailAndPasswordHashIsNotNull(String email);

}
