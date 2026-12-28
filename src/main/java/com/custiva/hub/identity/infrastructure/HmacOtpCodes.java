package com.custiva.hub.identity.infrastructure;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.HexFormat;

import com.custiva.hub.identity.application.IdentityProperties;
import com.custiva.hub.identity.application.OtpCodes;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.stereotype.Component;

/** Keyed, because all four-digit codes can be hashed in an instant if only the database leaks. */
@Component
class HmacOtpCodes implements OtpCodes {

	private final SecretKeySpec key;

	private final OtpGenerator generator;

	HmacOtpCodes(IdentityProperties properties, OtpGenerator generator) {
		this.generator = generator;
		this.key = new SecretKeySpec(properties.otpSecret().getBytes(StandardCharsets.UTF_8), "HmacSHA256");
	}

	@Override
	public String generate() {
		return generator.generate();
	}

	@Override
	public String hash(String code) {
		try {
			Mac mac = Mac.getInstance(key.getAlgorithm());
			mac.init(key);
			return HexFormat.of().formatHex(mac.doFinal(code.getBytes(StandardCharsets.UTF_8)));
		}
		catch (GeneralSecurityException ex) {
			throw new IllegalStateException(ex);
		}
	}

}
