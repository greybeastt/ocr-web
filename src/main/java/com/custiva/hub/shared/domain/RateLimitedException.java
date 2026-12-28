package com.custiva.hub.shared.domain;

import java.time.Duration;

public class RateLimitedException extends DomainException {

	private final Duration retryAfter;

	public RateLimitedException(Duration retryAfter) {
		super("RATE_LIMITED", "Too many requests. Try again later.");
		this.retryAfter = retryAfter;
	}

	public Duration retryAfter() {
		return retryAfter;
	}

}
