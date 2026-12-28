package com.custiva.hub.identity.infrastructure;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

interface OtpChallengeEntities extends JpaRepository<OtpChallengeEntity, UUID> {

}
