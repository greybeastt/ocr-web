package com.custiva.hub.identity.application;

import java.time.Instant;

/** @param expiresAt when the access token expires */
public record Tokens(String accessToken, String refreshToken, Instant expiresAt) {

	@Override
	public String toString() {
		return "Tokens[expiresAt=" + expiresAt + "]";
	}

}
