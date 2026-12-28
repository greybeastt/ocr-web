package com.custiva.hub.onboarding.web;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

import com.custiva.hub.shared.domain.UnauthorizedException;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Profile({ "local", "mobile-dev" })
class LocalOperatorLogin {

	// Stable across restarts so the same local Operator can replay its decisions.
	private static final UUID OPERATOR = UUID.fromString("c0d51399-cc84-4898-bfe2-2924a616ec6a");
	private final SecretKeySpec key;
	private final String password;
	private final Clock clock;

	LocalOperatorLogin(@Value("${custiva.operator.password:}") String password, Clock clock) {
		this.password = password;
		this.clock = clock;
		byte[] secret = new byte[32];
		new SecureRandom().nextBytes(secret);
		key = new SecretKeySpec(secret, "HmacSHA256");
	}

	record Login(String password) {
	}

	record Session(String accessToken, Instant expiresAt) {
	}

	@PostMapping("/auth/operator")
	Session signIn(@RequestBody Login login) {
		if (password.strip().length() < 16 || login.password() == null || !MessageDigest.isEqual(
				password.getBytes(StandardCharsets.UTF_8), login.password().getBytes(StandardCharsets.UTF_8))) {
			throw new UnauthorizedException("UNAUTHORIZED", "Invalid Operator credentials.");
		}
		Instant now = clock.instant();
		Instant expires = now.plusSeconds(900);
		var claims = JwtClaimsSet.builder().subject(OPERATOR.toString()).issuedAt(now).expiresAt(expires).build();
		var header = JwsHeader.with(MacAlgorithm.HS256).build();
		return new Session(NimbusJwtEncoder.withSecretKey(key).build()
			.encode(JwtEncoderParameters.from(header, claims)).getTokenValue(), expires);
	}

	@Bean
	@Order(2)
	SecurityFilterChain staff(HttpSecurity http, AuthenticationEntryPoint unauthorized) throws Exception {
		// A separate signing key prevents the local seller JWT secret from granting staff privileges.
		var decoder = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
		return http.securityMatcher("/v1/operator/**").csrf(AbstractHttpConfigurer::disable)
			.sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
			.authorizeHttpRequests(a -> a.anyRequest().authenticated())
			.oauth2ResourceServer(server -> server.jwt(jwt -> jwt.decoder(decoder)).authenticationEntryPoint(unauthorized))
			.exceptionHandling(errors -> errors.authenticationEntryPoint(unauthorized)).build();
	}

}
