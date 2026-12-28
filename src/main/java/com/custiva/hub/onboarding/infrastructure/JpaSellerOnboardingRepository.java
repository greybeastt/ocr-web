package com.custiva.hub.onboarding.infrastructure;

import java.util.Optional;
import java.util.UUID;

import com.custiva.hub.onboarding.domain.SellerOnboarding;
import com.custiva.hub.onboarding.domain.SellerOnboardingRepository;
import com.custiva.hub.shared.domain.SellerId;

import org.springframework.stereotype.Repository;

@Repository
class JpaSellerOnboardingRepository implements SellerOnboardingRepository {

	private final SellerOnboardingEntities entities;

	JpaSellerOnboardingRepository(SellerOnboardingEntities entities) {
		this.entities = entities;
	}

	@Override
	public Optional<SellerOnboarding> find(SellerId sellerId) {
		return entities.findById(sellerId.value()).map(SellerOnboardingEntity::toDomain);
	}

	@Override
	public Optional<SellerOnboarding> lock(SellerId sellerId) {
		// The transaction holds the only SQLite connection until commit or rollback.
		return find(sellerId);
	}

	/**
	 * Within one transaction this reuses the entity that {@link #find} loaded, so its version still guards against
	 * concurrent changes.
	 */
	@Override
	public void save(SellerOnboarding onboarding) {
		SellerOnboardingEntity entity = entities.findById(onboarding.sellerId().value())
			.orElseGet(() -> new SellerOnboardingEntity(onboarding.sellerId().value()));
		entity.copyFrom(onboarding);
		entities.saveAndFlush(entity);
	}

}
