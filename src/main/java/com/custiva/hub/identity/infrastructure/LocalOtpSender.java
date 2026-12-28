package com.custiva.hub.identity.infrastructure;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import com.custiva.hub.identity.application.OtpSender;
import com.custiva.hub.identity.application.SentOtpCodes;
import com.custiva.hub.identity.domain.EgyptianMobile;
import com.custiva.hub.identity.domain.OtpChannel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Only local development can log and look up codes.
 */
@Component
@Profile("local")
class LocalOtpSender implements OtpSender, SentOtpCodes {

	private static final Logger log = LoggerFactory.getLogger(LocalOtpSender.class);

	private final Map<EgyptianMobile, String> latest = new ConcurrentHashMap<>();

	@Override
	public void send(EgyptianMobile phone, OtpChannel channel, String code) {
		latest.put(phone, code);
		log.info("OTP for {} by {}: {}", phone.value(), channel, code);
	}

	@Override
	public Optional<String> latest(EgyptianMobile phone) {
		return Optional.ofNullable(latest.get(phone));
	}

}
