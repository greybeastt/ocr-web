package com.custiva.hub.onboarding.infrastructure;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

import com.custiva.hub.onboarding.domain.Application;
import com.custiva.hub.onboarding.domain.Branch;
import com.custiva.hub.onboarding.domain.Offering;
import com.custiva.hub.onboarding.domain.PersonalDetails;
import com.custiva.hub.onboarding.domain.Review;
import com.custiva.hub.onboarding.domain.SellerOnboarding;
import com.custiva.hub.onboarding.domain.SellerType;
import com.custiva.hub.onboarding.domain.ShopDetails;
import com.custiva.hub.shared.domain.SellerId;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Convert;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embeddable;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/** Storage shape of {@link SellerOnboarding}. Holds no rules. */
@Entity
@Table(name = "seller_onboarding")
class SellerOnboardingEntity {

	@Id
	private UUID sellerId;

	@Enumerated(EnumType.STRING)
	private Offering offering;

	@Enumerated(EnumType.STRING)
	private SellerType sellerType;

	@Enumerated(EnumType.STRING)
	private ShopDetails.Kind shopKind;

	private String shopName;

	@Convert(converter = OptionsConverter.class)
	private List<String> shopSectors;

	@Convert(converter = OptionsConverter.class)
	private List<String> shopFormats;

	@Convert(converter = OptionsConverter.class)
	private List<String> shopSubjects;

	@Convert(converter = OptionsConverter.class)
	private List<String> shopServices;

	@Convert(converter = OptionsConverter.class)
	private List<String> shopFields;

	private String firstName;

	private String lastName;

	private String countryCode;

	private String governorateId;

	private String jobTitle;

	private String socialMediaUrl;

	private Integer branchCount;

	private String taxCardNumber;

	private String commercialRegisterNumber;

	@ElementCollection
	@CollectionTable(name = "seller_authorised_brand", joinColumns = @JoinColumn(name = "seller_id"))
	@OrderColumn(name = "position")
	private List<BrandRow> authorisedBrands = new ArrayList<>();

	@ElementCollection
	@CollectionTable(name = "seller_branch", joinColumns = @JoinColumn(name = "seller_id"))
	@MapKeyColumn(name = "slot")
	private Map<Integer, BranchRow> branches = new HashMap<>();

	private boolean branchesConfirmed;

	private UUID applicationId;
	private UUID frontId;
	private Integer frontKey;
	private UUID backId;
	private Integer backKey;
	private Instant submittedAt;
	private String submissionKey;
	private UUID reviewAttempt;

	@Enumerated(EnumType.STRING)
	private Review.Outcome reviewOutcome;

	@Version
	private Integer version;

	protected SellerOnboardingEntity() {
	}

	SellerOnboardingEntity(UUID sellerId) {
		this.sellerId = sellerId;
	}

	void copyFrom(SellerOnboarding source) {
		Application draft = source.application();
		applicationId = draft.id();
		frontId = draft.front() == null ? null : draft.front().id();
		frontKey = draft.front() == null ? null : draft.front().keyVersion();
		backId = draft.back() == null ? null : draft.back().id();
		backKey = draft.back() == null ? null : draft.back().keyVersion();
		submittedAt = draft.submittedAt();
		submissionKey = draft.submissionKey();
		reviewAttempt = draft.attempt();
		reviewOutcome = draft.outcome();
		offering = source.offering();
		sellerType = source.sellerType();
		copyShop(source.shopDetails());
		copyPersonal(source.personalDetails());
		branchesConfirmed = source.branchesConfirmed();
		branches.keySet().retainAll(source.branches().keySet());
		source.branches().forEach((slot, branch) -> {
			BranchRow row = BranchRow.of(branch);
			if (!row.equals(branches.get(slot))) {
				branches.put(slot, row);
			}
		});
	}

	private void copyShop(ShopDetails details) {
		shopKind = details == null ? null : details.kind();
		shopName = details == null ? null : details.name();
		shopSectors = details instanceof ShopDetails.Market it ? it.sectors() : null;
		shopFormats = details instanceof ShopDetails.Education it ? it.formats() : null;
		shopSubjects = details instanceof ShopDetails.Education it ? it.subjects() : null;
		shopServices = details instanceof ShopDetails.Workshop it ? it.services() : null;
		shopFields = details instanceof ShopDetails.Workshop it ? it.fields() : null;
	}

	/** Personal details are never cleared once given, so null means "not given yet". */
	private void copyPersonal(PersonalDetails details) {
		if (details == null) {
			return;
		}
		firstName = details.firstName();
		lastName = details.lastName();
		countryCode = details.countryCode();
		governorateId = details.governorateId();
		jobTitle = details.jobTitle();
		socialMediaUrl = details.socialMediaUrl();
		branchCount = details.branchCount();
		taxCardNumber = details.taxCardNumber();
		commercialRegisterNumber = details.commercialRegisterNumber();
		List<BrandRow> rows = details.authorisedBrands()
			.stream()
			.map(brand -> new BrandRow(brand.brandName(), brand.certificateReference()))
			.toList();
		if (!rows.equals(List.copyOf(authorisedBrands))) {
			authorisedBrands.clear();
			authorisedBrands.addAll(rows);
		}
	}

	SellerOnboarding toDomain() {
		TreeMap<Integer, Branch> domainBranches = new TreeMap<>();
		branches.forEach((slot, row) -> domainBranches.put(slot, row.toDomain()));
		return SellerOnboarding.restore(new SellerId(sellerId), offering, sellerType, shop(), personal(),
				domainBranches, branchesConfirmed, new Application(applicationId, version,
						frontId == null ? null : new Application.Image(frontId, frontKey),
						backId == null ? null : new Application.Image(backId, backKey), submittedAt, submissionKey,
						reviewAttempt, reviewOutcome));
	}

	private ShopDetails shop() {
		return switch (shopKind) {
			case null -> null;
			case MARKET -> new ShopDetails.Market(shopName, shopSectors);
			case EDUCATION -> new ShopDetails.Education(shopName, shopFormats, shopSubjects);
			case WORKSHOP -> new ShopDetails.Workshop(shopName, shopServices, shopFields);
		};
	}

	private PersonalDetails personal() {
		if (branchCount == null) {
			return null;
		}
		return new PersonalDetails(firstName, lastName, countryCode, governorateId, jobTitle, socialMediaUrl,
				branchCount, taxCardNumber, commercialRegisterNumber,
				authorisedBrands.stream()
					.map(row -> new PersonalDetails.AuthorisedBrand(row.brandName(), row.certificateReference()))
					.toList());
	}

	@Embeddable
	record BrandRow(String brandName, String certificateReference) {
	}

	@Embeddable
	record BranchRow(String name, double latitude, double longitude, String governorateId, String cityId,
			String addressDetails, String landmark, String phone) {

		static BranchRow of(Branch it) {
			return new BranchRow(it.name(), it.location().latitude(), it.location().longitude(), it.governorateId(),
					it.cityId(), it.addressDetails(), it.landmark(), it.phone());
		}

		Branch toDomain() {
			return new Branch(name, new Branch.Coordinates(latitude, longitude), governorateId, cityId, addressDetails,
					landmark, phone);
		}

	}

}
