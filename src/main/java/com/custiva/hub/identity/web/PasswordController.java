package com.custiva.hub.identity.web;

import com.custiva.hub.identity.application.PasswordSignInService;
import com.custiva.hub.identity.domain.EmailAddress;
import com.custiva.hub.identity.web.AuthMessages.PasswordSignInRequest;
import com.custiva.hub.identity.web.AuthMessages.PasswordSignUpRequest;
import com.custiva.hub.identity.web.AuthMessages.SessionResponse;
import jakarta.validation.Valid;

import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Profile({ "local", "mobile-dev" })
@RequestMapping("/auth")
class PasswordController {

	private final PasswordSignInService passwords;

	private final SessionResponses responses;

	PasswordController(PasswordSignInService passwords, SessionResponses responses) {
		this.passwords = passwords;
		this.responses = responses;
	}

	@PostMapping("/password/sign-up")
	@ResponseStatus(HttpStatus.CREATED)
	SessionResponse signUp(@Valid @RequestBody PasswordSignUpRequest request) {
		return responses.of(passwords.signUp(new EmailAddress(request.email()), request.password()));
	}

	@PostMapping("/password/sign-in")
	SessionResponse signIn(@Valid @RequestBody PasswordSignInRequest request) {
		return responses.of(passwords.signIn(new EmailAddress(request.email()), request.password()));
	}
}
