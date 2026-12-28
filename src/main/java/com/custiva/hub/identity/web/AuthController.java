package com.custiva.hub.identity.web;

import java.time.Clock;
import java.util.UUID;

import com.custiva.hub.identity.application.GoogleSignInService;
import com.custiva.hub.identity.application.OtpService;
import com.custiva.hub.identity.application.SessionService;
import com.custiva.hub.identity.application.Tokens;
import com.custiva.hub.identity.domain.EgyptianMobile;
import com.custiva.hub.identity.domain.OtpChallenge;
import com.custiva.hub.identity.domain.OtpRejectedException;
import com.custiva.hub.identity.web.AuthMessages.GoogleRequest;
import com.custiva.hub.identity.web.AuthMessages.OtpChallengeResponse;
import com.custiva.hub.identity.web.AuthMessages.OtpRequest;
import com.custiva.hub.identity.web.AuthMessages.RefreshRequest;
import com.custiva.hub.identity.web.AuthMessages.ResendRequest;
import com.custiva.hub.identity.web.AuthMessages.SessionResponse;
import com.custiva.hub.identity.web.AuthMessages.VerifyRequest;
import com.custiva.hub.shared.web.Problems;
import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/auth")
class AuthController {

	private final OtpService otp;

	private final GoogleSignInService google;

	private final SessionService sessions;

	private final SessionResponses responses;

	private final Clock clock;

	AuthController(OtpService otp, GoogleSignInService google, SessionService sessions,
			SessionResponses responses, Clock clock) {
		this.otp = otp;
		this.google = google;
		this.sessions = sessions;
		this.responses = responses;
		this.clock = clock;
	}

	@PostMapping("/otp/challenges")
	@ResponseStatus(HttpStatus.CREATED)
	OtpChallengeResponse requestCode(@Valid @RequestBody OtpRequest request) {
		EgyptianMobile phone = new EgyptianMobile(request.phone());
		OtpChallenge challenge = switch (request.purpose()) {
			case SIGN_IN -> otp.requestSignIn(phone);
			case SIGN_UP -> otp.requestSignUp(phone, request.acceptedTermsVersion(), request.acknowledgedPrivacyVersion());
		};
		return OtpChallengeResponse.of(challenge, clock.instant());
	}

	@PostMapping("/otp/challenges/{challengeId}/verify")
	SessionResponse verify(@PathVariable UUID challengeId, @Valid @RequestBody VerifyRequest request) {
		return responses.of(otp.verify(challengeId, request.code()));
	}

	@PostMapping("/otp/challenges/{challengeId}/resend")
	OtpChallengeResponse resend(@PathVariable UUID challengeId, @Valid @RequestBody ResendRequest request) {
		return OtpChallengeResponse.of(otp.resend(challengeId, request.channel()), clock.instant());
	}

	@PostMapping("/google")
	SessionResponse google(@Valid @RequestBody GoogleRequest request) {
		return responses.of(google.signIn(request.idToken()));
	}

	@PostMapping("/token/refresh")
	Tokens refresh(@Valid @RequestBody RefreshRequest request) {
		return sessions.refresh(request.refreshToken());
	}

	@ExceptionHandler
	ProblemDetail handle(OtpRejectedException ex) {
		HttpStatus status = switch (ex.reason()) {
			case OTP_INCORRECT -> HttpStatus.UNPROCESSABLE_CONTENT;
			case OTP_EXPIRED -> HttpStatus.GONE;
			case OTP_ATTEMPTS_EXHAUSTED -> HttpStatus.CONFLICT;
		};
		ProblemDetail problem = Problems.of(status, ex.code(), ex.getMessage());
		problem.setProperty("attemptsRemaining", ex.attemptsRemaining());
		problem.setProperty("voiceCallAvailable", ex.voiceCallAvailable());
		return problem;
	}

}
