package com.custiva.hub.identity.application;

import java.util.Optional;

public interface GoogleTokenVerifier {

	/** Empty when the token is not a valid Google ID token for this app. */
	Optional<GoogleUser> verify(String idToken);

	/** @param email may be null */
	record GoogleUser(String subject, String email) {
	}

}
