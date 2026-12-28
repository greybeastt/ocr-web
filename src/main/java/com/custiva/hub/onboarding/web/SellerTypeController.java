package com.custiva.hub.onboarding.web;

import java.util.Arrays;
import java.util.List;

import com.custiva.hub.onboarding.domain.Offering;
import com.custiva.hub.onboarding.domain.SellerType;
import com.custiva.hub.onboarding.domain.ShopDetails;
import com.custiva.hub.shared.web.DataResponse;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
class SellerTypeController {

	record SellerTypeOption(SellerType code, String label, String description, ShopDetails.Kind shopDetailsKind,
			int minBranchCount, List<String> requiredEvidence) {
	}

	@GetMapping("/catalog/seller-types")
	DataResponse<SellerTypeOption> sellerTypes(@RequestParam Offering offering) {
		return new DataResponse<>(Arrays.stream(SellerType.values())
			.filter(type -> type.isAvailableFor(offering))
			.map(SellerTypeController::option)
			.toList());
	}

	private static SellerTypeOption option(SellerType type) {
		return switch (type) {
			case INDIVIDUAL_SELLER -> option(type, "An Individual Seller",
					"You sell products as an individual, working from home or online");
			case EDUCATOR -> option(type, "Educator / Trainer",
					"You teach independently as an individual, offering live sessions, workshops, or pre-recorded lessons");
			case BUSINESS_OWNER -> option(type, "Business Owner",
					"You operate a registered business entity, commercial workshop, store, or company.");
			case MAKER -> option(type, "MakeSell / Artisan / Manufacturer",
					"You make products that help handmade makers create their own");
			case INSTITUTION -> option(type, "Institution, academy",
					"You represent an established educational facility, training academy, school, learning center etc...");
		};
	}

	private static SellerTypeOption option(SellerType type, String label, String description) {
		return new SellerTypeOption(type, label, description, type.shopDetailsKind(), type.minBranchCount(),
				type.requiredEvidence());
	}

}
