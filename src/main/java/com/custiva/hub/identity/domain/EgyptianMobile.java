package com.custiva.hub.identity.domain;

import java.util.regex.Pattern;

import com.custiva.hub.shared.domain.InvalidFieldException;

/** An Egyptian mobile number in E.164, for example {@code +201024458873}. */
public record EgyptianMobile(String value) {

	private static final Pattern FORMAT = Pattern.compile("\\+201[0125]\\d{8}");

	public EgyptianMobile {
		if (value == null || !FORMAT.matcher(value).matches()) {
			throw new InvalidFieldException("phone", "INVALID", "Enter a valid Egyptian mobile number.");
		}
	}

}
