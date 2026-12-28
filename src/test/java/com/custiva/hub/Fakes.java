package com.custiva.hub;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Optional;

import com.custiva.hub.identity.application.GoogleTokenVerifier;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

@TestConfiguration(proxyBeanMethods = false)
class Fakes {

	@Bean
	@Primary
	TestClock testClock() {
		return new TestClock();
	}

	/** Accepts {@code google:<subject>}. */
	@Bean
	@Primary
	GoogleTokenVerifier fakeGoogle() {
		return token -> token.startsWith("google:")
				? Optional.of(new GoogleTokenVerifier.GoogleUser(token.substring(7), "seller@example.com"))
				: Optional.empty();
	}

	/** Starts at the real time and moves only forward, when told to. Microseconds, like the real clock bean. */
	static class TestClock extends Clock {

		private Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);

		void advance(Duration duration) {
			now = now.plus(duration);
		}

		@Override
		public Instant instant() {
			return now;
		}

		@Override
		public ZoneId getZone() {
			return ZoneOffset.UTC;
		}

		@Override
		public Clock withZone(ZoneId zone) {
			throw new UnsupportedOperationException();
		}

	}

}
