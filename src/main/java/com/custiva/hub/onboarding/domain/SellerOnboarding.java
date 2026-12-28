package com.custiva.hub.onboarding.domain;

import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.SortedMap;
import java.util.TreeMap;

import com.custiva.hub.shared.domain.ConflictException;
import com.custiva.hub.shared.domain.InvalidFieldException;
import com.custiva.hub.shared.domain.NotFoundException;
import com.custiva.hub.shared.domain.SellerId;

/** Aggregate root: one seller's registration, from the first choice to the last step. */
public class SellerOnboarding {

	private final SellerId sellerId;

	private Offering offering;

	private SellerType sellerType;

	private ShopDetails shopDetails;

	private PersonalDetails personalDetails;

	private final SortedMap<Integer, Branch> branches;

	private boolean branchesConfirmed;

	private Application application;

	private SellerOnboarding(SellerId sellerId, SortedMap<Integer, Branch> branches) {
		this.sellerId = Objects.requireNonNull(sellerId);
		this.branches = branches;
	}

	public static SellerOnboarding start(SellerId sellerId) {
		SellerOnboarding onboarding = new SellerOnboarding(sellerId, new TreeMap<>());
		onboarding.application = Application.draft();
		return onboarding;
	}

	/** Rebuilds saved state. For repositories only. */
	public static SellerOnboarding restore(SellerId sellerId, Offering offering, SellerType sellerType,
			ShopDetails shopDetails, PersonalDetails personalDetails, SortedMap<Integer, Branch> branches,
			boolean branchesConfirmed, Application application) {
		SellerOnboarding onboarding = new SellerOnboarding(sellerId, new TreeMap<>(branches));
		onboarding.offering = offering;
		onboarding.sellerType = sellerType;
		onboarding.shopDetails = shopDetails;
		onboarding.personalDetails = personalDetails;
		onboarding.branchesConfirmed = branchesConfirmed;
		onboarding.application = application;
		return onboarding;
	}

	/** The first unfinished step. */
	public OnboardingStep currentStep() {
		if (application.submitted()) {
			return OnboardingStep.COMPLETED;
		}
		if (offering == null) {
			return OnboardingStep.OFFERING;
		}
		if (sellerType == null) {
			return OnboardingStep.SELLER_TYPE;
		}
		if (shopDetails == null) {
			return OnboardingStep.SHOP_DETAILS;
		}
		if (personalDetails == null || personalDetails.missingField(sellerType) != null) {
			return OnboardingStep.PERSONAL_DETAILS;
		}
		return personalDetails.branchCount() == 0 || branchesConfirmed ? OnboardingStep.DOCUMENTS : OnboardingStep.BRANCHES;
	}

	/** Clears the seller type and shop details when the type is not available for the new offering. */
	public void chooseOffering(Offering newOffering) {
		application.requireEditable();
		offering = Objects.requireNonNull(newOffering);
		if (sellerType != null && !sellerType.isAvailableFor(newOffering)) {
			sellerType = null;
			shopDetails = null;
		}
	}

	/** Clears shop details that were entered for a different kind of shop. */
	public void chooseSellerType(SellerType newType) {
		requireReached(OnboardingStep.SELLER_TYPE);
		if (!newType.isAvailableFor(offering)) {
			throw new InvalidFieldException("sellerType", "SELLER_TYPE_NOT_AVAILABLE",
					"This seller type does not match what you offer.");
		}
		sellerType = newType;
		if (shopDetails != null && shopDetails.kind() != newType.shopDetailsKind()) {
			shopDetails = null;
		}
	}

	public void describeShop(ShopDetails details) {
		requireReached(OnboardingStep.SHOP_DETAILS);
		if (details.kind() != sellerType.shopDetailsKind()) {
			throw new InvalidFieldException("kind", "SHOP_KIND_MISMATCH",
					"These shop details do not match the seller type.");
		}
		shopDetails = details;
	}

	public void providePersonalDetails(PersonalDetails details) {
		requireReached(OnboardingStep.PERSONAL_DETAILS);
		if (!branches.isEmpty() && branches.lastKey() > details.branchCount()) {
			throw new ConflictException("BRANCH_SLOTS_IN_USE", "Branch " + branches.lastKey() + " is already filled in.");
		}
		String missing = details.missingField(sellerType);
		if (missing != null) {
			throw new InvalidFieldException(missing, "REQUIRED", "Required for this seller type.");
		}
		personalDetails = details;
	}

	public void saveBranch(int slot, Branch branch) {
		requireReached(OnboardingStep.BRANCHES);
		if (slot < 1 || slot > personalDetails.branchCount()) {
			throw new NotFoundException("NOT_FOUND", "There is no branch " + slot + ".");
		}
		branches.put(slot, Objects.requireNonNull(branch));
	}

	/** One filled branch is enough; the rest can stay empty. */
	public void confirmBranches() {
		requireReached(OnboardingStep.BRANCHES);
		if (branches.isEmpty()) {
			throw new ConflictException("NO_BRANCHES_ADDED", "Add at least one branch first.");
		}
		branchesConfirmed = true;
	}

	public Application application() {
		return application;
	}

	public void requireDocuments() {
		requireReached(OnboardingStep.DOCUMENTS);
	}

	public void replaceImage(Application.Side side, Application.Image image, List<Correction> fixes) {
		if (!application.submitted()) {
			requireDocuments();
		}
		application = application.replace(side, image, fixes);
	}

	public void decide(Review review) {
		application = application.decided(review);
	}

	public void reopen(java.util.UUID next, String key, java.time.Instant now, boolean reconsider,
			Review review, boolean used, List<Correction> fixes) {
		application = application.reopen(next, key, now, reconsider, review, used, fixes);
	}

	public void correctRegister(String number, List<Correction> fixes) {
		application.requireCorrection(Correction.REGISTER, fixes);
		if (number == null || number.strip().equals(personalDetails.commercialRegisterNumber())) {
			throw new InvalidFieldException(Correction.REGISTER, "INVALID", "Provide a corrected register number.");
		}
		var p = personalDetails;
		personalDetails = new PersonalDetails(p.firstName(), p.lastName(), p.countryCode(), p.governorateId(),
				p.jobTitle(), p.socialMediaUrl(), p.branchCount(), p.taxCardNumber(), number, p.authorisedBrands());
	}

	public void submit(String key, java.time.Instant now) {
		requireDocuments();
		application = application.submit(key, now);
	}

	private void requireReached(OnboardingStep step) {
		application.requireEditable();
		if (currentStep().compareTo(step) < 0) {
			throw new ConflictException("STEP_NOT_AVAILABLE", "Finish the earlier steps first.");
		}
	}

	public SellerId sellerId() {
		return sellerId;
	}

	public Offering offering() {
		return offering;
	}

	public SellerType sellerType() {
		return sellerType;
	}

	public ShopDetails shopDetails() {
		return shopDetails;
	}

	public PersonalDetails personalDetails() {
		return personalDetails;
	}

	/** Filled branches by slot number. */
	public SortedMap<Integer, Branch> branches() {
		return Collections.unmodifiableSortedMap(branches);
	}

	public boolean branchesConfirmed() {
		return branchesConfirmed;
	}

}
