package com.custiva.hub.identity.infrastructure;

import com.custiva.hub.identity.application.OtpSender;
import com.custiva.hub.identity.domain.EgyptianMobile;
import com.custiva.hub.identity.domain.OtpChannel;
import com.custiva.hub.shared.domain.UnavailableException;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("mobile-dev & !local")
class MobileDevOtp implements OtpSender {

	@Override
	public void send(EgyptianMobile phone, OtpChannel channel, String code) {
		throw new UnavailableException("OTP_UNAVAILABLE", "OTP delivery is unavailable.");
	}

}
