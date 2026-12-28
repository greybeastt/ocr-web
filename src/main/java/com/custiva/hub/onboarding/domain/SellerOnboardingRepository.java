package com.custiva.hub.onboarding.domain;

import java.util.Optional;

import com.custiva.hub.shared.domain.SellerId;

public interface SellerOnboardingRepository {

	Optional<SellerOnboarding> find(SellerId sellerId);

	Optional<SellerOnboarding> lock(SellerId sellerId);

	void save(SellerOnboarding onboarding);

}
