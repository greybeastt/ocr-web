package com.custiva.hub.identity.infrastructure;

import com.custiva.hub.identity.application.OtpSender;
import com.custiva.hub.identity.domain.EgyptianMobile;
import com.custiva.hub.identity.domain.OtpChannel;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("mobile-dev & !local")
class MobileDevOtp implements OtpSender {

	// Codes are always 1234 here, so there is nothing to deliver.
	@Override
	public void send(EgyptianMobile phone, OtpChannel channel, String code) {
	}

}
