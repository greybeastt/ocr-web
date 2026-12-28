package com.custiva.hub.onboarding;

import com.custiva.hub.shared.domain.SellerId;

/** What other modules may ask about onboarding. */
public interface SellerOnboardings {

	/** A seller who has not started yet gets an empty state at the first step. */
	OnboardingView currentState(SellerId sellerId);

}
