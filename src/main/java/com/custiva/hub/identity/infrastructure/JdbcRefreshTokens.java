package com.custiva.hub.identity.infrastructure;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;

import com.custiva.hub.identity.application.RefreshTokens;
import com.custiva.hub.shared.domain.SellerId;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Stores only token hashes. Plain SHA-256 is enough because tokens are 256 random bits. */
@Repository
class JdbcRefreshTokens implements RefreshTokens {

	private final JdbcClient jdbc;

	private final SecureRandom random = new SecureRandom();

	JdbcRefreshTokens(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	@Override
	public String issue(SellerId sellerId, UUID familyId, Instant expiresAt) {
		byte[] bytes = new byte[32];
		random.nextBytes(bytes);
		String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
		jdbc.sql("insert into refresh_token (token_hash, seller_id, family_id, expires_at) values (?, ?, ?, ?)")
			.params(hash(token), sellerId.value(), familyId, Timestamp.from(expiresAt))
			.update();
		return token;
	}

	@Override
	public Optional<Grant> redeem(String token, Instant now) {
		Timestamp at = Timestamp.from(now);
		return jdbc.sql("""
				update refresh_token set used_at = ?
				where token_hash = ? and used_at is null and expires_at > ?
				returning seller_id, family_id""")
			.params(at, hash(token), at)
			.query((rs, row) -> new Grant(new SellerId(UUID.fromString(rs.getString("seller_id"))),
					UUID.fromString(rs.getString("family_id"))))
			.optional();
	}

	@Override
	public void revokeFamilyOf(String token) {
		jdbc.sql("""
				delete from refresh_token
				where family_id = (select family_id from refresh_token where token_hash = ?)""")
			.param(hash(token))
			.update();
	}

	private static String hash(String token) {
		try {
			return HexFormat.of()
				.formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
		}
		catch (NoSuchAlgorithmException ex) {
			throw new IllegalStateException(ex);
		}
	}

}
