package com.custiva.hub.onboarding.domain;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import com.custiva.hub.shared.domain.ConflictException;
import com.custiva.hub.shared.domain.InvalidFieldException;

/** File references stay private. Only Copy metadata is exposed to the app. */
public record Paper(Copy copy, Application.Image file, UUID checkId, Instant submittedAt, Instant checkedAt,
		String returnReason, Integer affectedPage) {

	public record Copy(UUID copyId, String filename, String mediaType, long size, int pages, Instant uploadedAt,
			String uploader) {
	}

	public record Confirmation(UUID copyId, String agreementVersion, boolean signedConfirmed) {
	}

	public static Paper attach(String name, String type, long size, int pages, Instant now, String uploader,
			Application.Image file) {
		return new Paper(new Copy(UUID.randomUUID(), name, type, size, pages, now, uploader), file,
				null, null, null, null, null);
	}

	public boolean pending() {
		return checkId != null && checkedAt == null;
	}

	public Instant targetAt() {
		return pending() ? submittedAt.plus(Duration.ofHours(24)) : null;
	}

	public Paper submit(Instant now) {
		return new Paper(copy, file, UUID.randomUUID(), now, null, null, null);
	}

	public Paper checked(Review decision, Integer page) {
		if (!pending() || !checkId.equals(decision.id()) || decision.kind() != Review.Kind.PAPER_SIGNATURE) {
			throw new ConflictException("STALE_REVIEW", "This copy is no longer under review.");
		}
		boolean returned = decision.outcome() == Review.Outcome.COPY_REJECTED;
		if (page != null && (!returned || page < 1 || page > copy.pages())) {
			throw new InvalidFieldException("affectedPage", "INVALID", "Choose a page in the returned copy.");
		}
		return new Paper(copy, file, checkId, submittedAt, decision.at(), returned ? decision.reason() : null, page);
	}

}
