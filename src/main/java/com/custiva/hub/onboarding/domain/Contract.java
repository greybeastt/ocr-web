package com.custiva.hub.onboarding.domain;

import java.time.Instant;
import java.util.UUID;

import com.custiva.hub.shared.domain.ConflictException;
import com.custiva.hub.shared.domain.InvalidFieldException;

public record Contract(int version, Text text, String agreementVersion, Receipt receipt, Paper paper) {

	public record Text(String version, String agreement, String refundVersion, String refundAnnex,
			String offersVersion, String offersAnnex) {
	}

	public record Signature(String agreementVersion, String refundVersion, String offersVersion, String fullName,
			boolean agreed) {
	}

	public record Receipt(UUID reference, String signer, Instant signedAt, String method, String agreementVersion) {
	}

	public static Contract ready(Text text) {
		return new Contract(0, text, text.version() + "-0", null, null);
	}

	public String status() {
		if (receipt != null) {
			return "signed";
		}
		if (paper == null) {
			return "ready";
		}
		if (paper.pending()) {
			return "pending_check";
		}
		return paper.returnReason() != null ? "copy_rejected" : "copy_attached";
	}

	public boolean active(boolean consentCurrent) {
		return receipt != null && consentCurrent;
	}

	public String nextAction(boolean consentCurrent) {
		if (!consentCurrent) {
			return "renew_consent";
		}
		return switch (status()) {
			case "signed" -> "home";
			case "pending_check" -> "check_signature";
			case "copy_attached" -> "send_copy";
			case "copy_rejected" -> "replace_copy";
			default -> "review_agreement";
		};
	}

	public Contract sign(Signature input, Instant now) {
		requireReady();
		validate(input);
		Receipt signed = new Receipt(UUID.randomUUID(), input.fullName().strip(), now, "digital", agreementVersion);
		return new Contract(version + 1, text, agreementVersion, signed, null);
	}

	public void validate(Signature input) {
		if (!input.agreed()) {
			throw invalid("agreed");
		}
		if (input.fullName() == null || input.fullName().isBlank() || input.fullName().length() > 150
				|| input.fullName().codePoints().anyMatch(Character::isISOControl)) {
			throw invalid("fullName");
		}
		if (!agreementVersion.equals(input.agreementVersion()) || !text.refundVersion().equals(input.refundVersion())
				|| !text.offersVersion().equals(input.offersVersion())) {
			throw new ConflictException("AGREEMENT_CHANGED", "Review the current agreement and both annexes.");
		}
	}

	public void requireUpload() {
		if (receipt != null || (paper != null && paper.pending())) {
			throw locked();
		}
	}

	public Contract attach(Paper replacement) {
		requireUpload();
		if (replacement == null && !"copy_attached".equals(status())) {
			throw locked();
		}
		return new Contract(version + 1, text, agreementVersion, null, replacement);
	}

	public Contract send(Paper.Confirmation input, Instant now) {
		if (!"copy_attached".equals(status()) || !paper.copy().copyId().equals(input.copyId())
				|| !agreementVersion.equals(input.agreementVersion())) {
			throw new ConflictException("COPY_CHANGED", "Review the current attachment and agreement.");
		}
		if (!input.signedConfirmed()) {
			throw invalid("signedConfirmed");
		}
		return new Contract(version + 1, text, agreementVersion, null, paper.submit(now));
	}

	public Contract checked(Review decision, Integer page) {
		if (paper == null || receipt != null) {
			throw locked();
		}
		Paper checked = paper.checked(decision, page);
		Receipt signed = decision.outcome() == Review.Outcome.SIGNED
				? new Receipt(UUID.randomUUID(), checked.copy().uploader(), decision.at(), "paper", agreementVersion)
				: null;
		return new Contract(version + 1, text, agreementVersion, signed, checked);
	}

	private static ConflictException locked() {
		return new ConflictException("CONTRACT_LOCKED", "This action is unavailable for the current contract.");
	}

	private void requireReady() {
		requireUpload();
		if (paper != null && paper.returnReason() == null) {
			throw locked();
		}
	}

	private static InvalidFieldException invalid(String field) {
		return new InvalidFieldException(field, "INVALID", "Check the contract details.");
	}

}
