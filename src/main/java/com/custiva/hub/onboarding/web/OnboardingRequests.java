package com.custiva.hub.onboarding.web;

import java.util.List;

import com.custiva.hub.onboarding.domain.Branch;
import com.custiva.hub.onboarding.domain.Offering;
import com.custiva.hub.onboarding.domain.PersonalDetails;
import com.custiva.hub.onboarding.domain.SellerType;
import com.custiva.hub.onboarding.domain.ShopDetails;
import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.hibernate.validator.constraints.URL;
import org.hibernate.validator.constraints.UniqueElements;

/** Request bodies for {@link OnboardingController}. */
final class OnboardingRequests {

	private OnboardingRequests() {
	}

	record OfferingRequest(@NotNull Offering offering) {
	}

	record SellerTypeRequest(@NotNull SellerType sellerType) {
	}

	@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "kind")
	@JsonSubTypes({ @JsonSubTypes.Type(value = MarketRequest.class, name = "market"),
			@JsonSubTypes.Type(value = EducationRequest.class, name = "education"),
			@JsonSubTypes.Type(value = WorkshopRequest.class, name = "workshop") })
	sealed interface ShopDetailsRequest {

		ShopDetails toDomain();

	}

	record MarketRequest(@NotBlank @Size(max = 100) String name,
			@NotEmpty @UniqueElements List<@NotNull String> sectors) implements ShopDetailsRequest {

		@Override
		public ShopDetails toDomain() {
			return new ShopDetails.Market(name.strip(), sectors);
		}

	}

	record EducationRequest(@NotBlank @Size(max = 100) String name,
			@NotEmpty @UniqueElements List<@NotNull String> formats,
			@NotEmpty @UniqueElements List<@NotNull String> subjects) implements ShopDetailsRequest {

		@Override
		public ShopDetails toDomain() {
			return new ShopDetails.Education(name.strip(), formats, subjects);
		}

	}

	record WorkshopRequest(@NotBlank @Size(max = 100) String name,
			@NotEmpty @UniqueElements List<@NotNull String> services,
			@NotEmpty @UniqueElements List<@NotNull String> fields) implements ShopDetailsRequest {

		@Override
		public ShopDetails toDomain() {
			return new ShopDetails.Workshop(name.strip(), services, fields);
		}

	}

	record PersonalDetailsRequest(@NotBlank @Size(max = 50) String firstName, @NotBlank @Size(max = 50) String lastName,
			@NotNull @Pattern(regexp = "[A-Z]{2}") String countryCode, @NotBlank String governorateId,
			@NotBlank String jobTitle, @Size(max = 2000) @URL(regexp = "^https?://.*") String socialMediaUrl,
			@NotNull @Min(0) Integer branchCount, @Pattern(regexp = "\\d{9}") String taxCardNumber,
			String commercialRegisterNumber,
			@NotNull List<@NotNull @Valid AuthorisedBrandRequest> authorisedBrands, String acceptedTermsVersion,
			String acknowledgedPrivacyVersion) {

		PersonalDetails toDomain() {
			return new PersonalDetails(firstName.strip(), lastName.strip(), countryCode, governorateId, jobTitle,
					socialMediaUrl, branchCount, taxCardNumber, commercialRegisterNumber,
					authorisedBrands.stream()
						.map(brand -> new PersonalDetails.AuthorisedBrand(brand.brandName().strip(),
								brand.certificateReference().strip()))
						.toList());
		}

	}

	record AuthorisedBrandRequest(@NotBlank @Size(max = 100) String brandName,
			@NotBlank @Size(max = 50) String certificateReference) {
	}

	record BranchRequest(@Size(max = 100) String name, @NotNull @Valid CoordinatesRequest location,
			@NotBlank String governorateId, @NotBlank String cityId, @NotBlank @Size(max = 250) String addressDetails,
			@Size(max = 150) String landmark, @Pattern(regexp = "\\+[1-9]\\d{6,14}") String phone) {

		Branch toDomain() {
			return new Branch(name, new Branch.Coordinates(location.latitude(), location.longitude()), governorateId,
					cityId, addressDetails.strip(), landmark, phone);
		}

	}

	record CoordinatesRequest(@NotNull @DecimalMin("-90") @DecimalMax("90") Double latitude,
			@NotNull @DecimalMin("-180") @DecimalMax("180") Double longitude) {
	}

}
