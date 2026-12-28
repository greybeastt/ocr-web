package com.custiva.hub.onboarding.domain;

import java.util.Optional;

import com.custiva.hub.shared.domain.SellerId;

public interface Contracts {

	Contract current(SellerId owner);

	Optional<Contract> replay(SellerId owner, String command, String key);

	void append(SellerId owner, Contract contract, String command, String key);

}
