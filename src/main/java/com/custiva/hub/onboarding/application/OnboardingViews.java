package com.custiva.hub.onboarding.application;

import java.util.List;
import java.util.Locale;
import java.util.stream.IntStream;

import com.custiva.hub.onboarding.OnboardingView;
import com.custiva.hub.onboarding.OnboardingView.AuthorisedBrandView;
import com.custiva.hub.onboarding.OnboardingView.BranchSlotView;
import com.custiva.hub.onboarding.OnboardingView.BranchView;
import com.custiva.hub.onboarding.OnboardingView.CoordinatesView;
import com.custiva.hub.onboarding.OnboardingView.EducationView;
import com.custiva.hub.onboarding.OnboardingView.MarketView;
import com.custiva.hub.onboarding.OnboardingView.PersonalDetailsView;
import com.custiva.hub.onboarding.OnboardingView.ShopDetailsView;
import com.custiva.hub.onboarding.OnboardingView.WorkshopView;
import com.custiva.hub.onboarding.domain.Branch;
import com.custiva.hub.onboarding.domain.PersonalDetails;
import com.custiva.hub.onboarding.domain.Review;
import com.custiva.hub.onboarding.domain.SellerOnboarding;
import com.custiva.hub.onboarding.domain.ShopDetails;

final class OnboardingViews {

	private OnboardingViews() {
	}

	static String nextAction(SellerOnboarding onboarding, Rounds rounds) {
		var app = onboarding.application();
		if (!app.submitted()) {
			return code(onboarding.currentStep());
		}
		return app.nextAction(app.outcome() == Review.Outcome.FIXES_NEEDED
				? rounds.corrections(app.attempt()) : List.of());
	}

	static OnboardingView of(SellerOnboarding onboarding, Rounds rounds) {
		return of(onboarding, nextAction(onboarding, rounds));
	}

	static OnboardingView of(SellerOnboarding onboarding, String action) {
		return new OnboardingView(code(onboarding.currentStep()), action, code(onboarding.offering()),
				code(onboarding.sellerType()), shop(onboarding.shopDetails()), personal(onboarding.personalDetails()),
				slots(onboarding));
	}

	private static String code(Enum<?> value) {
		return value == null ? null : value.name().toLowerCase(Locale.ROOT);
	}

	private static ShopDetailsView shop(ShopDetails details) {
		return switch (details) {
			case null -> null;
			case ShopDetails.Market it -> new MarketView(code(it.kind()), it.name(), it.sectors());
			case ShopDetails.Education it -> new EducationView(code(it.kind()), it.name(), it.formats(), it.subjects());
			case ShopDetails.Workshop it -> new WorkshopView(code(it.kind()), it.name(), it.services(), it.fields());
		};
	}

	private static PersonalDetailsView personal(PersonalDetails it) {
		if (it == null) {
			return null;
		}
		return new PersonalDetailsView(it.firstName(), it.lastName(), it.countryCode(), it.governorateId(),
				it.jobTitle(), it.socialMediaUrl(), it.branchCount(), it.taxCardNumber(), it.commercialRegisterNumber(),
				it.authorisedBrands()
					.stream()
					.map(brand -> new AuthorisedBrandView(brand.brandName(), brand.certificateReference()))
					.toList());
	}

	private static List<BranchSlotView> slots(SellerOnboarding onboarding) {
		if (onboarding.personalDetails() == null) {
			return List.of();
		}
		return IntStream.rangeClosed(1, onboarding.personalDetails().branchCount())
			.mapToObj(slot -> new BranchSlotView(slot, branch(onboarding.branches().get(slot))))
			.toList();
	}

	private static BranchView branch(Branch it) {
		if (it == null) {
			return null;
		}
		return new BranchView(it.name(), new CoordinatesView(it.location().latitude(), it.location().longitude()),
				it.governorateId(), it.cityId(), it.addressDetails(), it.landmark(), it.phone());
	}

}
