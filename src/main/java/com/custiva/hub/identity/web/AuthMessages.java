package com.custiva.hub.identity.web;

import java.time.Instant;
import java.util.UUID;

import com.custiva.hub.identity.application.Tokens;
import com.custiva.hub.identity.domain.OtpChallenge;
import com.custiva.hub.identity.domain.OtpChannel;
import com.custiva.hub.onboarding.OnboardingView;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Request and response bodies for {@link AuthController} and {@link LocalAuthController}. */
final class AuthMessages {

	private AuthMessages() {
	}

	/** {@code acceptedTermsVersion} is required for sign-up; the service checks it. */
	record OtpRequest(@NotNull OtpChallenge.Purpose purpose, @NotNull String phone, String acceptedTermsVersion,
			String acknowledgedPrivacyVersion) {
	}

	record VerifyRequest(@NotNull @Pattern(regexp = "\\d{4}") String code) {
	}

	record ResendRequest(@NotNull OtpChannel channel) {
	}

	record GoogleRequest(@NotBlank String idToken) {
	}

	record PasswordSignUpRequest(@NotBlank String email, @NotBlank @Size(min = 8) String password) {

		@Override
		public String toString() {
			return "PasswordSignUpRequest[email=" + email + "]";
		}

	}

	record PasswordSignInRequest(@NotBlank String email, @NotBlank String password) {

		@Override
		public String toString() {
			return "PasswordSignInRequest[email=" + email + "]";
		}

	}

	record SentCodeResponse(String phone, String code) {
	}

	record RefreshRequest(@NotBlank String refreshToken) {
	}

	record OtpChallengeResponse(UUID id, String phone, OtpChannel channel, int codeLength, Instant expiresAt,
			Instant resendAvailableAt, int attemptsRemaining, boolean voiceCallAvailable) {

		static OtpChallengeResponse of(OtpChallenge it, Instant now) {
			return new OtpChallengeResponse(it.id(), it.phone().value(), it.channel(), OtpChallenge.CODE_LENGTH,
					it.expiresAt(), it.resendAvailableAt(), it.attemptsRemaining(), it.voiceCallAvailable(now));
		}

	}

	record SessionResponse(Tokens tokens, boolean isNewAccount, SellerResponse seller, OnboardingView onboarding) {
	}

	record SellerResponse(UUID id, String phone, String email, String acceptedTermsVersion) {
	}

}
