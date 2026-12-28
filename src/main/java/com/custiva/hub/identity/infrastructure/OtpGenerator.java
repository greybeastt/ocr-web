package com.custiva.hub.identity.infrastructure;

import java.security.SecureRandom;

import com.custiva.hub.identity.domain.OtpChallenge;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

interface OtpGenerator {

	String generate();

}

@Component
@Profile({ "local", "mobile-dev" })
class FixedOtpGenerator implements OtpGenerator {

	@Override
	public String generate() {
		return "1234";
	}

}

@Component
@Profile("!local & !mobile-dev")
class RandomOtpGenerator implements OtpGenerator {

	private final SecureRandom random = new SecureRandom();

	@Override
	public String generate() {
		return random.ints(OtpChallenge.CODE_LENGTH, 0, 10)
			.collect(StringBuilder::new, StringBuilder::append, StringBuilder::append)
			.toString();
	}

}
