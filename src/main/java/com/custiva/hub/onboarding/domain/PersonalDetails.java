package com.custiva.hub.onboarding.domain;

import java.util.List;

import com.custiva.hub.shared.domain.InvalidFieldException;

/**
 * @param socialMediaUrl may be null
 * @param authorisedBrands empty when the seller holds no authorised dealership
 */
public record PersonalDetails(String firstName, String lastName, String countryCode, String governorateId,
		String jobTitle, String socialMediaUrl, int branchCount, String taxCardNumber,
		String commercialRegisterNumber, List<AuthorisedBrand> authorisedBrands) {

	public PersonalDetails {
		if (branchCount < 0) {
			throw new InvalidFieldException("branchCount", "INVALID", "Branch count cannot be negative.");
		}
		if (commercialRegisterNumber != null) {
			commercialRegisterNumber = commercialRegisterNumber.strip();
			if (commercialRegisterNumber.isEmpty() || commercialRegisterNumber.length() > 30) {
				throw new InvalidFieldException("commercialRegisterNumber", "INVALID", "Enter 1 to 30 characters.");
			}
		}
		authorisedBrands = List.copyOf(authorisedBrands);
	}

	String missingField(SellerType type) {
		if (branchCount < type.minBranchCount()) {
			return "branchCount";
		}
		if (!type.requiredEvidence().isEmpty()) {
			if (taxCardNumber == null) {
				return "taxCardNumber";
			}
			if (commercialRegisterNumber == null) {
				return "commercialRegisterNumber";
			}
		}
		return null;
	}

	public record AuthorisedBrand(String brandName, String certificateReference) {
	}

}
