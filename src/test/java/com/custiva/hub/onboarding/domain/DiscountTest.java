package com.custiva.hub.onboarding.domain;

import java.math.BigDecimal;

import com.custiva.hub.shared.domain.InvalidFieldException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DiscountTest {

	@ParameterizedTest
	@EnumSource(value = Discount.Option.class, names = { "FIXED", "PERMANENT" })
	void percentageMustBeAboveZeroAndAtMostOneHundred(Discount.Option option) {
		assertThatThrownBy(() -> new Discount(option, null)).isInstanceOf(InvalidFieldException.class);
		assertThatThrownBy(() -> new Discount(option, BigDecimal.ZERO)).isInstanceOf(InvalidFieldException.class);
		assertThatThrownBy(() -> new Discount(option, new BigDecimal("100.01"))).isInstanceOf(InvalidFieldException.class);
		assertThat(new Discount(option, BigDecimal.valueOf(100)).percentage()).isEqualByComparingTo("100");
	}

	@Test
	void combinedOffersHaveNoPercentage() {
		assertThat(new Discount(Discount.Option.COMBINED, null).percentage()).isNull();
		assertThatThrownBy(() -> new Discount(Discount.Option.COMBINED, BigDecimal.ONE))
			.isInstanceOf(InvalidFieldException.class);
	}

}
