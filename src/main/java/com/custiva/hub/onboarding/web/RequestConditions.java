package com.custiva.hub.onboarding.web;

import com.custiva.hub.shared.domain.InvalidFieldException;
import com.custiva.hub.shared.domain.MissingVersionException;
import com.custiva.hub.shared.domain.StaleVersionException;

final class RequestConditions {

	static String requestKey(String value) {
		if (value == null || value.isBlank() || value.length() > 128) {
			throw new InvalidFieldException("Idempotency-Key", "INVALID", "Supply a key of 1 to 128 characters.");
		}
		return value;
	}

	static int version(String tag) {
		if (tag == null) {
			throw new MissingVersionException();
		}
		if (!tag.matches("\"[0-9]{1,9}\"")) {
			throw new StaleVersionException();
		}
		return Integer.parseInt(tag.substring(1, tag.length() - 1));
	}

	static Integer optionalVersion(String tag) {
		return tag == null ? null : version(tag);
	}

}
