package com.custiva.hub.shared.domain;

/** One input field breaks a rule. {@code code()} is the field-level code. */
public class InvalidFieldException extends DomainException {

	private final String field;

	public InvalidFieldException(String field, String code, String message) {
		super(code, message);
		this.field = field;
	}

	public String field() {
		return field;
	}

}
