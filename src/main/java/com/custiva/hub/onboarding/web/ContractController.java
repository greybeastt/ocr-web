package com.custiva.hub.onboarding.web;

import java.time.Instant;

import com.custiva.hub.legal.LegalDocument;
import com.custiva.hub.onboarding.application.ContractService;
import com.custiva.hub.onboarding.domain.Contract;
import com.custiva.hub.onboarding.domain.Paper;
import com.custiva.hub.shared.domain.SellerId;
import com.custiva.hub.shared.domain.UnavailableException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/seller")
class ContractController {

	private final ContractService contracts;

	private final Resource agreement;

	ContractController(ContractService contracts, @Value("${custiva.agreement-pdf:#{null}}") Resource agreement) {
		this.contracts = contracts;
		this.agreement = agreement;
	}

	record Consent(@NotBlank String version, @NotBlank String action) {
	}

	record State(int version, String status, String agreementVersion, String agreement, String refundVersion,
			String refundAnnex, String offersVersion, String offersAnnex, boolean consentCurrent, boolean active, String nextAction,
			Contract.Receipt receipt, ContractService.Support support, Paper.Copy copy, Instant submittedAt,
			Instant targetAt, Instant checkedAt, String returnReason, Integer affectedPage, String instructions) {
	}

	@PutMapping("/consents/{type}")
	Consent consent(@AuthenticationPrincipal Jwt jwt, @PathVariable LegalDocument.Type type,
			@Valid @RequestBody Consent input) {
		contracts.consent(owner(jwt), type, input.version(), input.action());
		return input;
	}

	@GetMapping("/home")
	ContractService.Home home(@AuthenticationPrincipal Jwt jwt) {
		return contracts.home(owner(jwt));
	}

	@GetMapping("/contract")
	ResponseEntity<State> current(@AuthenticationPrincipal Jwt jwt) {
		return response(contracts.current(owner(jwt)), HttpStatus.OK);
	}

	@PostMapping("/contract/signatures")
	ResponseEntity<State> sign(@AuthenticationPrincipal Jwt jwt, @RequestBody Contract.Signature signature,
			@RequestHeader(name = "If-Match", required = false) String tag,
			@RequestHeader(name = "Idempotency-Key", required = false) String key) {
		return response(contracts.sign(owner(jwt), RequestConditions.version(tag), RequestConditions.requestKey(key),
				signature), HttpStatus.CREATED);
	}

	@PutMapping(path = "/contract/paper-copy", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	ResponseEntity<State> attach(@AuthenticationPrincipal Jwt jwt,
			@RequestHeader(name = "If-Match", required = false) String tag,
			@RequestPart(name = "file", required = false) MultipartFile file) throws java.io.IOException {
		return response(contracts.attach(owner(jwt), RequestConditions.optionalVersion(tag), PaperUpload.read(file)), HttpStatus.OK);
	}

	@DeleteMapping("/contract/paper-copy")
	ResponseEntity<Void> remove(@AuthenticationPrincipal Jwt jwt,
			@RequestHeader(name = "If-Match", required = false) String tag) {
		contracts.remove(owner(jwt), RequestConditions.optionalVersion(tag));
		return ResponseEntity.noContent().build();
	}

	@PostMapping("/contract/signature-checks")
	ResponseEntity<State> check(@AuthenticationPrincipal Jwt jwt, @RequestBody Paper.Confirmation input,
			@RequestHeader(name = "If-Match", required = false) String tag,
			@RequestHeader(name = "Idempotency-Key", required = false) String key) {
		return response(contracts.send(owner(jwt), RequestConditions.version(tag), RequestConditions.requestKey(key),
				input), HttpStatus.CREATED);
	}

	@GetMapping("/contract/document")
	ResponseEntity<Resource> download(@AuthenticationPrincipal Jwt jwt) {
		contracts.requireApproved(owner(jwt));
		if (agreement == null || !agreement.isReadable()) {
			throw new UnavailableException("NO_AGREEMENT", "Agreement PDF is unavailable.");
		}
		return ResponseEntity.ok().cacheControl(CacheControl.noStore()).contentType(MediaType.APPLICATION_PDF)
			.header("Content-Disposition", "attachment; filename=agreement.pdf").body(agreement);
	}

	private static SellerId owner(Jwt jwt) {
		return SellerId.of(jwt.getSubject());
	}

	private static ResponseEntity<State> response(ContractService.View view, HttpStatus status) {
		Contract c = view.contract();
		var text = c.text();
		var paper = c.paper();
		var state = new State(c.version(), c.status(), c.agreementVersion(), text.agreement(), text.refundVersion(),
				text.refundAnnex(), text.offersVersion(), text.offersAnnex(),
				view.consentCurrent(), c.active(view.consentCurrent()), c.nextAction(view.consentCurrent()),
				c.receipt(), view.support(), paper == null ? null : paper.copy(),
				paper == null ? null : paper.submittedAt(), paper == null ? null : paper.targetAt(),
				paper == null ? null : paper.checkedAt(), paper == null ? null : paper.returnReason(),
				paper == null ? null : paper.affectedPage(),
				"Print the agreement, sign every page in blue ink, upload a readable copy and deliver the original.");
		return ResponseEntity.status(status).cacheControl(CacheControl.noStore())
			.eTag("\"" + c.version() + "\"").body(state);
	}

}
