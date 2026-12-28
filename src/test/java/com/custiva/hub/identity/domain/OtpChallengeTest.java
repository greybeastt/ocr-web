package com.custiva.hub.identity.domain;

import java.time.Duration;
import java.time.Instant;

import com.custiva.hub.identity.domain.OtpRejectedException.Reason;
import com.custiva.hub.shared.domain.ConflictException;
import com.custiva.hub.shared.domain.NotFoundException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

class OtpChallengeTest {

	private static final Instant NOW = Instant.parse("2026-12-15T10:00:00Z");

	private static final Duration COOLDOWN = Duration.ofSeconds(60);

	private final OtpChallenge challenge = OtpChallenge.issue(new EgyptianMobile("+201024458873"),
			OtpChallenge.Purpose.SIGN_IN, null, null, "right", NOW, COOLDOWN);

	@Test
	void acceptsTheRightCodeOnce() {
		challenge.verify("right", NOW);
		assertThatExceptionOfType(NotFoundException.class).isThrownBy(() -> challenge.verify("right", NOW));
	}

	@Test
	void offersAVoiceCallAfterTwoWrongCodes() {
		assertRejected("wrong", NOW, Reason.OTP_INCORRECT, 1, false);
		assertThatExceptionOfType(ConflictException.class)
			.isThrownBy(() -> challenge.reissue(OtpChannel.VOICE, "new", NOW, COOLDOWN));
		assertRejected("wrong", NOW, Reason.OTP_INCORRECT, 0, true);
		assertRejected("right", NOW, Reason.OTP_ATTEMPTS_EXHAUSTED, 0, true);

		challenge.reissue(OtpChannel.VOICE, "new", NOW, COOLDOWN);
		assertThat(challenge.attemptsRemaining()).isEqualTo(2);
		challenge.verify("new", NOW);
	}

	@Test
	void expiresAfterTenMinutes() {
		Instant expiry = NOW.plus(Duration.ofMinutes(10));
		assertRejected("right", expiry, Reason.OTP_EXPIRED, 0, true);
		challenge.verify("right", expiry.minusMillis(1));
	}

	private void assertRejected(String code, Instant at, Reason reason, int attemptsRemaining, boolean voice) {
		assertThatExceptionOfType(OtpRejectedException.class).isThrownBy(() -> challenge.verify(code, at))
			.satisfies(ex -> {
				assertThat(ex.reason()).isEqualTo(reason);
				assertThat(ex.attemptsRemaining()).isEqualTo(attemptsRemaining);
				assertThat(ex.voiceCallAvailable()).isEqualTo(voice);
			});
	}

}
