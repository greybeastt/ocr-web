package com.custiva.hub.identity.infrastructure;

import java.nio.charset.StandardCharsets;

import com.custiva.hub.identity.application.AccessTokens;
import com.custiva.hub.identity.application.IdentityProperties;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

@Configuration
class JwtConfig {

	@Bean
	JwtDecoder jwtDecoder(IdentityProperties properties) {
		return NimbusJwtDecoder.withSecretKey(key(properties)).macAlgorithm(MacAlgorithm.HS256).build();
	}

	@Bean
	AccessTokens accessTokens(IdentityProperties properties) {
		JwtEncoder encoder = NimbusJwtEncoder.withSecretKey(key(properties)).build();
		JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
		return (sellerId, issuedAt, expiresAt) -> encoder
			.encode(JwtEncoderParameters.from(header,
					JwtClaimsSet.builder()
						.subject(sellerId.value().toString())
						.issuedAt(issuedAt)
						.expiresAt(expiresAt)
						.build()))
			.getTokenValue();
	}

	private static SecretKey key(IdentityProperties properties) {
		return new SecretKeySpec(properties.jwtSecret().getBytes(StandardCharsets.UTF_8), "HmacSHA256");
	}

}
