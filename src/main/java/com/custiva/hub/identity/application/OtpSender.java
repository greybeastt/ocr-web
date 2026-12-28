package com.custiva.hub.identity.application;

import com.custiva.hub.identity.domain.EgyptianMobile;
import com.custiva.hub.identity.domain.OtpChannel;

/** Delivers a code through an SMS or voice provider. */
public interface OtpSender {

	void send(EgyptianMobile phone, OtpChannel channel, String code);

}
