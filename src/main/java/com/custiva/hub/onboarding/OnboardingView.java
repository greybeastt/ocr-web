package com.custiva.hub.onboarding;

import java.util.List;

/** The {@code Onboarding} schema of the contract. Enum values are already lower-case codes. */
public record OnboardingView(String currentStep, String nextAction, String offering, String sellerType, ShopDetailsView shopDetails,
		PersonalDetailsView personalDetails, List<BranchSlotView> branches) {

	public sealed interface ShopDetailsView {

		String kind();

		String name();

	}

	public record MarketView(String kind, String name, List<String> sectors) implements ShopDetailsView {
	}

	public record EducationView(String kind, String name, List<String> formats,
			List<String> subjects) implements ShopDetailsView {
	}

	public record WorkshopView(String kind, String name, List<String> services,
			List<String> fields) implements ShopDetailsView {
	}

	public record PersonalDetailsView(String firstName, String lastName, String countryCode, String governorateId,
			String jobTitle, String socialMediaUrl, int branchCount, String taxCardNumber,
			String commercialRegisterNumber, List<AuthorisedBrandView> authorisedBrands) {
	}

	public record AuthorisedBrandView(String brandName, String certificateReference) {
	}

	/** {@code branch} is null while the slot is empty. */
	public record BranchSlotView(int slot, BranchView branch) {
	}

	public record BranchView(String name, CoordinatesView location, String governorateId, String cityId,
			String addressDetails, String landmark, String phone) {
	}

	public record CoordinatesView(double latitude, double longitude) {
	}

}
