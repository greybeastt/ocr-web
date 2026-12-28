package com.custiva.hub.identity.application;

import java.time.Duration;
import java.util.List;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * @param jwtSecret HS256 key for access tokens
 * @param otpSecret HMAC key for stored OTP codes
 * @param googleClientIds accepted Google ID token audiences; empty disables Google sign-in
 * @param accessTokenTtl access token lifetime
 * @param refreshTokenTtl refresh token lifetime
 * @param otpResendCooldown minimum wait between two codes to the same phone
 * @param otpMaxSendsPerHour limit per phone
 */
@Validated
@ConfigurationProperties("custiva.identity")
public record IdentityProperties(@NotNull @Size(min = 32) String jwtSecret, @NotNull @Size(min = 32) String otpSecret,
		@DefaultValue List<String> googleClientIds, @NotNull Duration accessTokenTtl, @NotNull Duration refreshTokenTtl,
		@NotNull Duration otpResendCooldown, @Min(1) int otpMaxSendsPerHour) {
}
