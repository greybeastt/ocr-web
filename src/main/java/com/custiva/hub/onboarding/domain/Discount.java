package com.custiva.hub.onboarding.domain;

import java.math.BigDecimal;

import com.custiva.hub.shared.domain.InvalidFieldException;

public record Discount(Option optionCode, BigDecimal percentage) {

	public enum Option {
		PERMANENT, FIXED, COMBINED
	}

	public Discount {
		if (optionCode == null) {
			throw new InvalidFieldException("optionCode", "REQUIRED", "Choose a discount option.");
		}
		if (optionCode == Option.COMBINED) {
			if (percentage != null) {
				throw new InvalidFieldException("percentage", "INVALID", "Omit the percentage for combined offers.");
			}
		}
		else if (percentage == null || percentage.signum() <= 0 || percentage.compareTo(BigDecimal.valueOf(100)) > 0) {
			throw new InvalidFieldException("percentage", "INVALID", "Enter a percentage above zero and at most 100.");
		}
	}
}
