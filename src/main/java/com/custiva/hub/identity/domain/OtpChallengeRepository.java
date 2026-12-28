package com.custiva.hub.identity.domain;

import java.util.Optional;
import java.util.UUID;

public interface OtpChallengeRepository {

	/** Locks the challenge until the transaction ends, so parallel guesses cannot share one try. */
	Optional<OtpChallenge> findForUpdate(UUID id);

	void save(OtpChallenge challenge);

}
