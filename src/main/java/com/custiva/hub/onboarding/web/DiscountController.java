package com.custiva.hub.onboarding.web;

import java.util.List;

import com.custiva.hub.onboarding.application.OnboardingService;
import com.custiva.hub.onboarding.domain.Discount;
import com.custiva.hub.shared.domain.SellerId;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/seller/discount-selection")
class DiscountController {

	private final OnboardingService sellers;

	DiscountController(OnboardingService sellers) {
		this.sellers = sellers;
	}

	record Selection(List<Discount.Option> discountOptions, Discount discount) {
		Selection(Discount choice) {
			this(List.of(Discount.Option.values()), choice);
		}
	}

	@GetMapping
	Selection current(@AuthenticationPrincipal Jwt jwt) {
		return new Selection(sellers.discount(SellerId.of(jwt.getSubject())));
	}

	@PutMapping
	Selection select(@AuthenticationPrincipal Jwt jwt, @RequestBody Discount choice) {
		sellers.selectDiscount(SellerId.of(jwt.getSubject()), choice);
		return new Selection(choice);
	}
}
