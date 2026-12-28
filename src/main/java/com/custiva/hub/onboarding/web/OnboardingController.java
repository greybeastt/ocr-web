package com.custiva.hub.onboarding.web;

import com.custiva.hub.onboarding.OnboardingView;
import com.custiva.hub.onboarding.application.OnboardingService;
import com.custiva.hub.onboarding.web.OnboardingRequests.BranchRequest;
import com.custiva.hub.onboarding.web.OnboardingRequests.OfferingRequest;
import com.custiva.hub.onboarding.web.OnboardingRequests.PersonalDetailsRequest;
import com.custiva.hub.onboarding.web.OnboardingRequests.SellerTypeRequest;
import com.custiva.hub.onboarding.web.OnboardingRequests.ShopDetailsRequest;
import com.custiva.hub.shared.domain.SellerId;
import jakarta.validation.Valid;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/seller/onboarding")
class OnboardingController {

	private final OnboardingService onboarding;

	OnboardingController(OnboardingService onboarding) {
		this.onboarding = onboarding;
	}

	@GetMapping
	OnboardingView current(@AuthenticationPrincipal Jwt token) {
		return onboarding.currentState(seller(token));
	}

	@PutMapping("/offering")
	OnboardingView offering(@AuthenticationPrincipal Jwt token, @Valid @RequestBody OfferingRequest request) {
		return onboarding.chooseOffering(seller(token), request.offering());
	}

	@PutMapping("/seller-type")
	OnboardingView sellerType(@AuthenticationPrincipal Jwt token, @Valid @RequestBody SellerTypeRequest request) {
		return onboarding.chooseSellerType(seller(token), request.sellerType());
	}

	@PutMapping("/shop-details")
	OnboardingView shopDetails(@AuthenticationPrincipal Jwt token, @Valid @RequestBody ShopDetailsRequest request) {
		return onboarding.describeShop(seller(token), request.toDomain());
	}

	@PutMapping("/personal-details")
	OnboardingView personalDetails(@AuthenticationPrincipal Jwt token,
			@Valid @RequestBody PersonalDetailsRequest request) {
		return onboarding.providePersonalDetails(seller(token), request.toDomain(), request.acceptedTermsVersion(),
				request.acknowledgedPrivacyVersion());
	}

	@PutMapping("/branches/{slot}")
	OnboardingView branch(@AuthenticationPrincipal Jwt token, @PathVariable int slot,
			@Valid @RequestBody BranchRequest request) {
		return onboarding.saveBranch(seller(token), slot, request.toDomain());
	}

	@PostMapping("/branches/confirm")
	OnboardingView confirmBranches(@AuthenticationPrincipal Jwt token) {
		return onboarding.confirmBranches(seller(token));
	}

	private static SellerId seller(Jwt token) {
		return SellerId.of(token.getSubject());
	}

}
