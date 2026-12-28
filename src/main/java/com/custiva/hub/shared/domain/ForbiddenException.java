package com.custiva.hub.shared.domain;

public class ForbiddenException extends DomainException {

	public ForbiddenException() {
		super("access_denied", "This action is not allowed");
	}

}
