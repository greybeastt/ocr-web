package com.custiva.hub.identity.application;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import com.custiva.hub.identity.application.RefreshTokens.Grant;
import com.custiva.hub.shared.domain.SellerId;
import com.custiva.hub.shared.domain.UnauthorizedException;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SessionService {

	private final AccessTokens accessTokens;

	private final RefreshTokens refreshTokens;

	private final IdentityProperties properties;

	private final Clock clock;

	SessionService(AccessTokens accessTokens, RefreshTokens refreshTokens, IdentityProperties properties,
			Clock clock) {
		this.accessTokens = accessTokens;
		this.refreshTokens = refreshTokens;
		this.properties = properties;
		this.clock = clock;
	}

	@Transactional
	public Tokens open(SellerId sellerId) {
		return issue(sellerId, UUID.randomUUID());
	}

	/** Reusing a token suggests it was stolen, so that ends the whole session. The revocation must survive the throw. */
	@Transactional(noRollbackFor = UnauthorizedException.class)
	public Tokens refresh(String refreshToken) {
		Grant grant = refreshTokens.redeem(refreshToken, clock.instant()).orElseThrow(() -> {
			refreshTokens.revokeFamilyOf(refreshToken);
			return new UnauthorizedException("UNAUTHORIZED", "Sign in to continue.");
		});
		return issue(grant.sellerId(), grant.familyId());
	}

	private Tokens issue(SellerId sellerId, UUID familyId) {
		Instant now = clock.instant().truncatedTo(ChronoUnit.SECONDS);
		Instant expiresAt = now.plus(properties.accessTokenTtl());
		return new Tokens(accessTokens.issue(sellerId, now, expiresAt),
				refreshTokens.issue(sellerId, familyId, now.plus(properties.refreshTokenTtl())), expiresAt);
	}

}
