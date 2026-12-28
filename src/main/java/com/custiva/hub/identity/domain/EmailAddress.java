package com.custiva.hub.identity.domain;

import java.util.Locale;
import java.util.regex.Pattern;

import com.custiva.hub.shared.domain.InvalidFieldException;

/** An email address, trimmed and in lower case so that one address is one account. */
public record EmailAddress(String value) {

	private static final Pattern FORMAT = Pattern.compile("[^\\s@]+@[^\\s@]+\\.[^\\s@]+");

	private static final int MAX_LENGTH = 254;

	public EmailAddress {
		value = value == null ? "" : value.strip().toLowerCase(Locale.ROOT);
		if (value.length() > MAX_LENGTH || !FORMAT.matcher(value).matches()) {
			throw new InvalidFieldException("email", "INVALID", "Enter a valid email address.");
		}
	}

}
