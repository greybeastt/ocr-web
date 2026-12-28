package com.custiva.hub.identity.application;

import java.util.Optional;

import com.custiva.hub.identity.domain.EgyptianMobile;

/** Readable codes, so developers can finish the phone flow without an SMS. Exists only in the local profile. */
public interface SentOtpCodes {

	/** The last code sent to the phone, even if it has been used or has expired. */
	Optional<String> latest(EgyptianMobile phone);

}
