package com.custiva.hub.shared.domain;

public final class MissingVersionException extends DomainException {

	public MissingVersionException() {
		super("MISSING_VERSION", "Supply If-Match.");
	}

}
