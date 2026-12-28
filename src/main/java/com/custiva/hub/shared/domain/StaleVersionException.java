package com.custiva.hub.shared.domain;

public final class StaleVersionException extends DomainException {

	public StaleVersionException() {
		super("STALE_VERSION", "Reload the latest record.");
	}

}
