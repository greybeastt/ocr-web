package com.custiva.hub.identity.web;

import com.custiva.hub.identity.application.SentOtpCodes;
import com.custiva.hub.identity.domain.EgyptianMobile;
import com.custiva.hub.identity.web.AuthMessages.SentCodeResponse;
import com.custiva.hub.shared.domain.NotFoundException;

import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Profile("local")
@RequestMapping("/auth")
class LocalAuthController {

	private final SentOtpCodes codes;

	LocalAuthController(SentOtpCodes codes) {
		this.codes = codes;
	}

	/** The phone is in the path because an unescaped {@code +} in a query string means a space. */
	@GetMapping("/otp/codes/{phone}")
	SentCodeResponse latestCode(@PathVariable String phone) {
		EgyptianMobile mobile = new EgyptianMobile(phone);
		return codes.latest(mobile)
			.map(code -> new SentCodeResponse(mobile.value(), code))
			.orElseThrow(() -> new NotFoundException("OTP_CODE_NOT_FOUND",
					"No code was sent to this phone since the app started."));
	}

}
