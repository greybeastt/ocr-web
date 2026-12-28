package com.custiva.hub.identity.application;

import java.time.Instant;

import com.custiva.hub.shared.domain.SellerId;

public interface AccessTokens {

	String issue(SellerId sellerId, Instant issuedAt, Instant expiresAt);

}
