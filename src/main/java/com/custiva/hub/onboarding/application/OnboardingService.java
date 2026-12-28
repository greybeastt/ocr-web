package com.custiva.hub.onboarding.application;

import java.util.List;
import java.util.function.Consumer;

import com.custiva.hub.catalog.Catalog;
import com.custiva.hub.catalog.CatalogGroup;
import com.custiva.hub.legal.TermsConsent;
import com.custiva.hub.locations.Locations;
import com.custiva.hub.onboarding.OnboardingView;
import com.custiva.hub.onboarding.SellerOnboardings;
import com.custiva.hub.onboarding.domain.Branch;
import com.custiva.hub.onboarding.domain.Discount;
import com.custiva.hub.onboarding.domain.Discounts;
import com.custiva.hub.onboarding.domain.Offering;
import com.custiva.hub.onboarding.domain.PersonalDetails;
import com.custiva.hub.onboarding.domain.Review;
import com.custiva.hub.onboarding.domain.SellerOnboarding;
import com.custiva.hub.onboarding.domain.SellerOnboardingRepository;
import com.custiva.hub.onboarding.domain.SellerType;
import com.custiva.hub.onboarding.domain.ShopDetails;
import com.custiva.hub.shared.domain.ConflictException;
import com.custiva.hub.shared.domain.InvalidFieldException;
import com.custiva.hub.shared.domain.SellerId;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class OnboardingService implements SellerOnboardings {

	private final SellerOnboardingRepository onboardings;

	private final Catalog catalog;

	private final Locations locations;

	private final TermsConsent terms;
	private final ContractService contracts;
	private final Rounds rounds;
	private final Discounts discounts;

	OnboardingService(SellerOnboardingRepository onboardings, Catalog catalog, Locations locations,
			TermsConsent terms, ContractService contracts, Rounds rounds, Discounts discounts) {
		this.discounts = discounts;
		this.rounds = rounds;
		this.contracts = contracts;
		this.onboardings = onboardings;
		this.catalog = catalog;
		this.locations = locations;
		this.terms = terms;
	}

	@Override
	@Transactional(readOnly = true)
	public OnboardingView currentState(SellerId sellerId) {
		var registration = load(sellerId);
		if (registration.application().outcome() == Review.Outcome.APPROVED) {
			return OnboardingViews.of(registration, contracts.nextAction(sellerId));
		}
		return OnboardingViews.of(registration, rounds);
	}

	@Transactional(readOnly = true)
	public Discount discount(SellerId seller) {
		requireApproval(seller);
		return discounts.find(seller).orElse(null);
	}

	public void selectDiscount(SellerId seller, Discount choice) {
		requireApproval(seller);
		discounts.save(seller, choice);
	}

	private void requireApproval(SellerId seller) {
		if (load(seller).application().outcome() != Review.Outcome.APPROVED) {
			throw new ConflictException("NOT_APPROVED", "An approved application is required.");
		}
	}

	public OnboardingView chooseOffering(SellerId sellerId, Offering offering) {
		return change(sellerId, onboarding -> onboarding.chooseOffering(offering));
	}

	public OnboardingView chooseSellerType(SellerId sellerId, SellerType sellerType) {
		return change(sellerId, onboarding -> onboarding.chooseSellerType(sellerType));
	}

	public OnboardingView describeShop(SellerId sellerId, ShopDetails details) {
		switch (details) {
			case ShopDetails.Market market -> requireCodes("sectors", CatalogGroup.MARKET_SECTORS, market.sectors());
			case ShopDetails.Education education -> {
				requireCodes("formats", CatalogGroup.TEACHING_FORMATS, education.formats());
				requireCodes("subjects", CatalogGroup.TEACHING_SUBJECTS, education.subjects());
			}
			case ShopDetails.Workshop workshop -> {
				requireCodes("services", CatalogGroup.WORKSHOP_SERVICES, workshop.services());
				requireCodes("fields", CatalogGroup.WORKSHOP_FIELDS, workshop.fields());
			}
		}
		return change(sellerId, onboarding -> onboarding.describeShop(details));
	}

	/** Collect consent missing from registration and refresh outdated versions. */
	public OnboardingView providePersonalDetails(SellerId sellerId, PersonalDetails details,
			String acceptedTermsVersion, String acknowledgedPrivacyVersion) {
		requireCodes("jobTitle", CatalogGroup.JOB_TITLES, List.of(details.jobTitle()));
		if (!locations.governorateExists(details.governorateId(), details.countryCode())) {
			throw new InvalidFieldException("governorateId", "UNKNOWN", "Choose a governorate from the list.");
		}
		terms.checkConsent(sellerId, acceptedTermsVersion, acknowledgedPrivacyVersion);
		if (acknowledgedPrivacyVersion != null) {
			terms.acknowledgePrivacy(sellerId, acknowledgedPrivacyVersion);
		}
		if (acceptedTermsVersion != null) {
			terms.record(sellerId, acceptedTermsVersion);
		}
		return change(sellerId, onboarding -> onboarding.providePersonalDetails(details));
	}

	public OnboardingView saveBranch(SellerId sellerId, int slot, Branch branch) {
		if (!locations.cityExists(branch.cityId(), branch.governorateId())) {
			throw new InvalidFieldException("cityId", "UNKNOWN", "Choose a city in the selected governorate.");
		}
		return change(sellerId, onboarding -> onboarding.saveBranch(slot, branch));
	}

	public OnboardingView confirmBranches(SellerId sellerId) {
		return change(sellerId, SellerOnboarding::confirmBranches);
	}

	private OnboardingView change(SellerId sellerId, Consumer<SellerOnboarding> action) {
		SellerOnboarding onboarding = load(sellerId);
		action.accept(onboarding);
		onboardings.save(onboarding);
		return OnboardingViews.of(onboarding, rounds);
	}

	private SellerOnboarding load(SellerId sellerId) {
		return onboardings.find(sellerId).orElseGet(() -> SellerOnboarding.start(sellerId));
	}

	private void requireCodes(String field, CatalogGroup group, List<String> codes) {
		if (!catalog.containsAll(group, codes)) {
			throw new InvalidFieldException(field, "UNKNOWN", "Choose from the list.");
		}
	}

}
