package com.custiva.hub.onboarding.domain;

import java.util.List;

import com.custiva.hub.shared.domain.DomainException;
import com.custiva.hub.shared.domain.NotFoundException;
import com.custiva.hub.shared.domain.SellerId;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

class SellerOnboardingTest {

	private final SellerOnboarding onboarding = SellerOnboarding.start(SellerId.newId());

	@Test
	void walksThroughTheStepsInOrder() {
		assertThat(onboarding.currentStep()).isEqualTo(OnboardingStep.OFFERING);
		onboarding.chooseOffering(Offering.MARKET);
		assertThat(onboarding.currentStep()).isEqualTo(OnboardingStep.SELLER_TYPE);
		onboarding.chooseSellerType(SellerType.INDIVIDUAL_SELLER);
		assertThat(onboarding.currentStep()).isEqualTo(OnboardingStep.SHOP_DETAILS);
		onboarding.describeShop(market());
		assertThat(onboarding.currentStep()).isEqualTo(OnboardingStep.PERSONAL_DETAILS);
		onboarding.providePersonalDetails(personal(5));
		assertThat(onboarding.currentStep()).isEqualTo(OnboardingStep.BRANCHES);
		onboarding.saveBranch(1, branch());
		assertThat(onboarding.currentStep()).isEqualTo(OnboardingStep.BRANCHES);
		onboarding.confirmBranches();
		assertThat(onboarding.currentStep()).isEqualTo(OnboardingStep.DOCUMENTS);
	}

	@Test
	void refusesToSkipSteps() {
		assertRejected("STEP_NOT_AVAILABLE", () -> onboarding.chooseSellerType(SellerType.MAKER));
		assertRejected("STEP_NOT_AVAILABLE", () -> onboarding.describeShop(market()));
		assertRejected("STEP_NOT_AVAILABLE", () -> onboarding.providePersonalDetails(personal(1)));
		assertRejected("STEP_NOT_AVAILABLE", () -> onboarding.saveBranch(1, branch()));
		assertRejected("STEP_NOT_AVAILABLE", onboarding::confirmBranches);
	}

	@Test
	void sellerTypeMustFitTheOffering() {
		onboarding.chooseOffering(Offering.MARKET);
		assertRejected("SELLER_TYPE_NOT_AVAILABLE", () -> onboarding.chooseSellerType(SellerType.EDUCATOR));
	}

	@Test
	void changingTheOfferingClearsATypeThatNoLongerFits() {
		reachPersonalDetails();
		onboarding.chooseOffering(Offering.BOTH);
		assertThat(onboarding.shopDetails()).isNotNull();

		onboarding.chooseOffering(Offering.EDUCATIONAL_SERVICES);
		assertThat(onboarding.sellerType()).isNull();
		assertThat(onboarding.shopDetails()).isNull();
	}

	@Test
	void changingTheTypeKeepsShopDetailsOnlyForTheSameForm() {
		reachPersonalDetails();
		onboarding.chooseSellerType(SellerType.BUSINESS_OWNER);
		assertThat(onboarding.shopDetails()).isEqualTo(market());

		onboarding.chooseSellerType(SellerType.MAKER);
		assertThat(onboarding.shopDetails()).isNull();
		assertRejected("SHOP_KIND_MISMATCH", () -> onboarding.describeShop(market()));
	}

	@Test
	void branchCountCannotDropBelowAFilledSlot() {
		reachPersonalDetails();
		onboarding.providePersonalDetails(personal(3));
		onboarding.saveBranch(3, branch());
		assertRejected("BRANCH_SLOTS_IN_USE", () -> onboarding.providePersonalDetails(personal(2)));
		onboarding.providePersonalDetails(personal(4));
	}

	@Test
	void branchesStayWithinTheSlots() {
		reachPersonalDetails();
		onboarding.providePersonalDetails(personal(1));
		assertThatExceptionOfType(NotFoundException.class).isThrownBy(() -> onboarding.saveBranch(2, branch()));
		assertRejected("NO_BRANCHES_ADDED", onboarding::confirmBranches);
	}

	private void reachPersonalDetails() {
		onboarding.chooseOffering(Offering.MARKET);
		onboarding.chooseSellerType(SellerType.INDIVIDUAL_SELLER);
		onboarding.describeShop(market());
	}

	private static ShopDetails market() {
		return new ShopDetails.Market("Shop", List.of("yarn_threads"));
	}

	private static PersonalDetails personal(int branchCount) {
		return new PersonalDetails("Sarah", "Ahmed", "EG", "gov_cairo", "ceo", null, branchCount, "441802176",
				"12458-9331", List.of());
	}

	private static Branch branch() {
		return new Branch(null, new Branch.Coordinates(30, 31), "gov_cairo", "city_zamalek", "12 Street", null, null);
	}

	private static void assertRejected(String code, ThrowingCallable action) {
		assertThatExceptionOfType(DomainException.class).isThrownBy(action)
			.satisfies(ex -> assertThat(ex.code()).isEqualTo(code));
	}

}
