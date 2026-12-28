package com.custiva.hub.onboarding.domain;

import java.util.Objects;

/**
 * @param name private to the seller; may be null
 * @param landmark may be null
 * @param phone may be null
 */
public record Branch(String name, Coordinates location, String governorateId, String cityId, String addressDetails,
		String landmark, String phone) {

	public Branch {
		Objects.requireNonNull(location);
		Objects.requireNonNull(governorateId);
		Objects.requireNonNull(cityId);
		Objects.requireNonNull(addressDetails);
	}

	public record Coordinates(double latitude, double longitude) {
	}

}
