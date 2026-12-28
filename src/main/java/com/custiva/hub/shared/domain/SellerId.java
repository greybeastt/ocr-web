package com.custiva.hub.shared.domain;

import java.util.Objects;
import java.util.UUID;

/** Identifies a seller in every module. It is also the account id and the access token subject. */
public record SellerId(UUID value) {

	public SellerId {
		Objects.requireNonNull(value);
	}

	public static SellerId newId() {
		return new SellerId(UUID.randomUUID());
	}

	public static SellerId of(String value) {
		return new SellerId(UUID.fromString(value));
	}

}
