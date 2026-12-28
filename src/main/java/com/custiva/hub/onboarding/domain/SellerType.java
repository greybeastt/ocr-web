package com.custiva.hub.onboarding.domain;

import java.util.List;
import java.util.Set;

import static com.custiva.hub.onboarding.domain.Offering.BOTH;
import static com.custiva.hub.onboarding.domain.Offering.EDUCATIONAL_SERVICES;
import static com.custiva.hub.onboarding.domain.Offering.MARKET;

/**
 * Declared in display order (A06). The design says the offering limits the types but gives no mapping, so the
 * offerings below are an assumption (docs/api/README.md, question 6).
 */
public enum SellerType {

	INDIVIDUAL_SELLER(ShopDetails.Kind.MARKET, 0, Set.of(MARKET, BOTH)),
	EDUCATOR(ShopDetails.Kind.EDUCATION, 0, Set.of(EDUCATIONAL_SERVICES, BOTH)),
	BUSINESS_OWNER(ShopDetails.Kind.MARKET, 0, Set.of(MARKET, BOTH)),
	/** Sells products and also offers services such as equipment rental. */
	MAKER(ShopDetails.Kind.WORKSHOP, 0, Set.of(MARKET, EDUCATIONAL_SERVICES, BOTH)),
	INSTITUTION(ShopDetails.Kind.EDUCATION, 0, Set.of(EDUCATIONAL_SERVICES, BOTH));

	private final ShopDetails.Kind shopDetailsKind;

	private final Set<Offering> offerings;

	private final int minBranchCount;

	public int minBranchCount() {
		return minBranchCount;
	}

	public List<String> requiredEvidence() {
		return this == BUSINESS_OWNER || this == INSTITUTION
				? List.of("taxCardNumber", "commercialRegisterNumber") : List.of();
	}

	SellerType(ShopDetails.Kind shopDetailsKind, int minBranchCount, Set<Offering> offerings) {
		this.shopDetailsKind = shopDetailsKind;
		this.offerings = offerings;
		this.minBranchCount = minBranchCount;
	}

	public ShopDetails.Kind shopDetailsKind() {
		return shopDetailsKind;
	}

	public boolean isAvailableFor(Offering offering) {
		return offerings.contains(offering);
	}

}
