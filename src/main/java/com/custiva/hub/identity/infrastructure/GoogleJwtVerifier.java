package com.custiva.hub.identity.infrastructure;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import com.custiva.hub.identity.application.GoogleTokenVerifier;
import com.custiva.hub.identity.application.IdentityProperties;

import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.stereotype.Component;

/** Checks signature, expiry, issuer and audience as Google documents for ID tokens. */
@Component
class GoogleJwtVerifier implements GoogleTokenVerifier {

	private static final String KEYS = "https://www.googleapis.com/oauth2/v3/certs";

	private static final Set<String> ISSUERS = Set.of("https://accounts.google.com", "accounts.google.com");

	private final NimbusJwtDecoder decoder;

	GoogleJwtVerifier(IdentityProperties properties) {
		List<String> clientIds = properties.googleClientIds();
		decoder = NimbusJwtDecoder.withJwkSetUri(KEYS).build();
		decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(new JwtTimestampValidator(),
				new JwtClaimValidator<Object>(JwtClaimNames.ISS, issuer -> issuer != null && ISSUERS.contains(issuer.toString())),
				new JwtClaimValidator<List<String>>(JwtClaimNames.AUD,
						audience -> audience != null && audience.stream().anyMatch(clientIds::contains))));
	}

	/** Lets a failure to reach Google surface as a server error rather than as a bad token. */
	@Override
	public Optional<GoogleUser> verify(String idToken) {
		try {
			Jwt token = decoder.decode(idToken);
			return Optional.of(new GoogleUser(token.getSubject(), token.getClaimAsString("email")));
		}
		catch (BadJwtException ex) {
			return Optional.empty();
		}
	}

}
