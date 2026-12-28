package com.custiva.hub.onboarding.infrastructure;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

interface SellerOnboardingEntities extends JpaRepository<SellerOnboardingEntity, UUID> {

}
