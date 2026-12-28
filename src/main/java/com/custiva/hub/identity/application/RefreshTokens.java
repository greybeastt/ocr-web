package com.custiva.hub.identity.application;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import com.custiva.hub.shared.domain.SellerId;

/** Single-use refresh tokens. A family is the chain of tokens that started with one sign-in. */
public interface RefreshTokens {

	String issue(SellerId sellerId, UUID familyId, Instant expiresAt);

	/** Marks the token used. Empty when it is unknown, expired or already used. */
	Optional<Grant> redeem(String token, Instant now);

	/** Ends the session a replayed token belongs to. Does nothing for an unknown token. */
	void revokeFamilyOf(String token);

	record Grant(SellerId sellerId, UUID familyId) {
	}

}
