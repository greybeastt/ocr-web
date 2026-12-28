package com.custiva.hub.shared.domain;

public final class FileTooLargeException extends DomainException {

	public FileTooLargeException(String message) {
		super("CONTENT_TOO_LARGE", message);
	}

}
