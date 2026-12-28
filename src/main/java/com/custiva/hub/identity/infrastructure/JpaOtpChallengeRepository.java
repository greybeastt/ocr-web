package com.custiva.hub.identity.infrastructure;

import java.util.Optional;
import java.util.UUID;

import com.custiva.hub.identity.domain.OtpChallenge;
import com.custiva.hub.identity.domain.OtpChallengeRepository;

import org.springframework.stereotype.Repository;

@Repository
class JpaOtpChallengeRepository implements OtpChallengeRepository {

	private final OtpChallengeEntities entities;

	JpaOtpChallengeRepository(OtpChallengeEntities entities) {
		this.entities = entities;
	}

	@Override
	public Optional<OtpChallenge> findForUpdate(UUID id) {
		return entities.findById(id).map(OtpChallengeEntity::toDomain);
	}

	@Override
	public void save(OtpChallenge challenge) {
		OtpChallengeEntity entity = entities.findById(challenge.id())
			.orElseGet(() -> new OtpChallengeEntity(challenge.id()));
		entity.copyFrom(challenge);
		entities.saveAndFlush(entity);
	}

}
