package com.custiva.hub.shared.domain;

/** A broken business rule. {@code code} is part of the API contract; clients branch on it. */
public abstract class DomainException extends RuntimeException {

	private final String code;

	protected DomainException(String code, String message) {
		super(message);
		this.code = code;
	}

	public String code() {
		return code;
	}

}
