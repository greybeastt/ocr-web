package com.custiva.hub.shared.domain;

/** The request is valid but the current state does not allow it. */
public class ConflictException extends DomainException {

	public ConflictException(String code, String message) {
		super(code, message);
	}

}
