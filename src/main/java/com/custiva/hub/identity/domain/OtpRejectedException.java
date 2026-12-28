package com.custiva.hub.identity.domain;

import com.custiva.hub.shared.domain.DomainException;

/** The code was not accepted. Carries what the verify screen shows next. */
public class OtpRejectedException extends DomainException {

	public enum Reason {

		OTP_INCORRECT("That code is not right."), OTP_EXPIRED("This code expired after 10 minutes."),
		OTP_ATTEMPTS_EXHAUSTED("No tries left. Ask for a new code.");

		private final String message;

		Reason(String message) {
			this.message = message;
		}

	}

	private final Reason reason;

	private final int attemptsRemaining;

	private final boolean voiceCallAvailable;

	OtpRejectedException(Reason reason, int attemptsRemaining, boolean voiceCallAvailable) {
		super(reason.name(), reason.message);
		this.reason = reason;
		this.attemptsRemaining = attemptsRemaining;
		this.voiceCallAvailable = voiceCallAvailable;
	}

	public Reason reason() {
		return reason;
	}

	public int attemptsRemaining() {
		return attemptsRemaining;
	}

	public boolean voiceCallAvailable() {
		return voiceCallAvailable;
	}

}
