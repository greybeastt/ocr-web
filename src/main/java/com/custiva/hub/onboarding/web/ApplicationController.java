package com.custiva.hub.onboarding.web;

import java.io.IOException;
import java.util.Map;

import com.custiva.hub.onboarding.application.ApplicationService.State;
import com.custiva.hub.onboarding.application.ApplicationService;
import com.custiva.hub.onboarding.domain.Application.Side;
import com.custiva.hub.shared.domain.InvalidFieldException;
import com.custiva.hub.shared.domain.SellerId;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/seller/application")
class ApplicationController {

	private final ApplicationService applications;
	private final IdImageValidator images;

	ApplicationController(ApplicationService applications, IdImageValidator images) {
		this.applications = applications;
		this.images = images;
	}

	@GetMapping
	ResponseEntity<State> current(@AuthenticationPrincipal Jwt token) {
		return response(applications.current(SellerId.of(token.getSubject())), HttpStatus.OK);
	}

	@GetMapping("/id-images/{side}")
	ResponseEntity<byte[]> preview(@AuthenticationPrincipal Jwt token, @PathVariable Side side) {
		byte[] image = applications.preview(SellerId.of(token.getSubject()), side);
		return ResponseEntity.ok().cacheControl(CacheControl.noStore())
			.contentType(image[0] == (byte) 0xff ? MediaType.IMAGE_JPEG : MediaType.IMAGE_PNG).body(image);
	}

	@PutMapping(path = "/id-images/{side}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	ResponseEntity<State> replace(@AuthenticationPrincipal Jwt token, @PathVariable Side side,
			@RequestHeader(name = "If-Match", required = false) String tag,
			@RequestPart(name = "file", required = false) MultipartFile file) throws IOException {
		return response(applications.replace(SellerId.of(token.getSubject()), side, RequestConditions.optionalVersion(tag), images.read(file)),
				HttpStatus.OK);
	}

	@PostMapping("/submissions")
	ResponseEntity<State> submit(@AuthenticationPrincipal Jwt token,
			@RequestHeader(name = "If-Match", required = false) String tag,
			@RequestHeader(name = "Idempotency-Key", required = false) String key) {
		return response(applications.submit(SellerId.of(token.getSubject()), RequestConditions.version(tag), RequestConditions.requestKey(key), false),
				HttpStatus.CREATED);
	}

	@PostMapping("/review-requests")
	ResponseEntity<State> reconsider(@AuthenticationPrincipal Jwt token,
			@RequestHeader(name = "If-Match", required = false) String tag,
			@RequestHeader(name = "Idempotency-Key", required = false) String key) {
		return response(applications.submit(SellerId.of(token.getSubject()), RequestConditions.version(tag), RequestConditions.requestKey(key), true),
				HttpStatus.CREATED);
	}

	@PatchMapping
	ResponseEntity<State> correctRegister(@AuthenticationPrincipal Jwt token,
			@RequestHeader(name = "If-Match", required = false) String tag, @RequestBody Map<String, Object> input) {
		if (input.size() != 1 || !(input.get("commercialRegisterNumber") instanceof String number)) {
			throw new InvalidFieldException("commercialRegisterNumber", "INVALID", "Send only the corrected number.");
		}
		return response(applications.correctRegister(SellerId.of(token.getSubject()), RequestConditions.version(tag), number),
				HttpStatus.OK);
	}

	private static ResponseEntity<State> response(State state, HttpStatus status) {
		return ResponseEntity.status(status).cacheControl(CacheControl.noStore())
			.eTag("\"" + state.version() + "\"").body(state);
	}

}
