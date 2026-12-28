package com.custiva.hub.shared.domain;

public final class UnsupportedFileException extends DomainException {

	public UnsupportedFileException(String message) {
		super("UNSUPPORTED_MEDIA_TYPE", message);
	}

}
