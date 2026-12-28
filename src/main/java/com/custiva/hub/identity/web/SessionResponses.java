package com.custiva.hub.identity.web;

import com.custiva.hub.identity.application.SignedIn;
import com.custiva.hub.identity.domain.Account;
import com.custiva.hub.identity.web.AuthMessages.SellerResponse;
import com.custiva.hub.identity.web.AuthMessages.SessionResponse;
import com.custiva.hub.legal.TermsConsent;
import com.custiva.hub.onboarding.SellerOnboardings;

import org.springframework.stereotype.Component;

/** Builds the response every sign-in method returns. */
@Component
class SessionResponses {

	private final TermsConsent terms;

	private final SellerOnboardings onboardings;

	SessionResponses(TermsConsent terms, SellerOnboardings onboardings) {
		this.terms = terms;
		this.onboardings = onboardings;
	}

	SessionResponse of(SignedIn signedIn) {
		Account account = signedIn.account();
		SellerResponse seller = new SellerResponse(account.id().value(),
				account.phone() == null ? null : account.phone().value(), account.email(),
				terms.acceptedVersion(account.id()).orElse(null));
		return new SessionResponse(signedIn.tokens(), signedIn.isNewAccount(), seller,
				onboardings.currentState(account.id()));
	}

}
