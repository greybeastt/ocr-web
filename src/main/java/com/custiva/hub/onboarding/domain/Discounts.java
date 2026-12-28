package com.custiva.hub.onboarding.domain;

import java.util.Optional;

import com.custiva.hub.shared.domain.SellerId;

public interface Discounts {

	Optional<Discount> find(SellerId seller);

	void save(SellerId seller, Discount choice);

}
