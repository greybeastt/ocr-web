package com.custiva.hub.onboarding.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import com.custiva.hub.shared.domain.ConflictException;
import com.custiva.hub.shared.domain.ForbiddenException;
import com.custiva.hub.shared.domain.InvalidFieldException;
import com.custiva.hub.shared.domain.SellerId;

/** One immutable snapshot per step of a review attempt. A resubmission gets a new attempt. */
public record Review(UUID id, SellerId owner, Kind kind, int version, UUID reviewer, Outcome outcome,
		String reason, Instant at) {

	public enum Kind {
		APPLICATION, PAPER_SIGNATURE
	}

	public enum Outcome {
		PENDING, APPROVED, FIXES_NEEDED, REJECTED, SIGNED, COPY_REJECTED
	}

	/** Grants come from the authenticated staff context, never from the request body. */
	public record Operator(UUID id, Set<Kind> decisions, boolean evidenceAccess) {
		public Operator {
			Objects.requireNonNull(id);
			decisions = Set.copyOf(decisions);
		}
	}

	public record Status(Kind kind, Outcome outcome, String reason, Instant updatedAt) {
	}

	public static Review start(UUID attempt, SellerId seller, Kind kind, Instant now) {
		return new Review(attempt, seller, kind, 1, null, Outcome.PENDING, null, now);
	}

	public Status status(SellerId seller) {
		if (!owner.equals(seller)) {
			throw new ForbiddenException();
		}
		return new Status(kind, outcome, reason, at);
	}

	public void requirePermission(Operator actor) {
		if (!actor.decisions().contains(kind) || owner.value().equals(actor.id())) {
			throw new ForbiddenException();
		}
	}

	public void requireOpen(Operator actor) {
		requirePermission(actor);
		if (outcome != Outcome.PENDING) {
			throw new ForbiddenException();
		}
	}

	public void requireEvidenceAccess(Operator actor) {
		requireOpen(actor);
		if (!actor.evidenceAccess()) {
			throw new ForbiddenException();
		}
	}

	public Review decide(Operator actor, Outcome result, String explanation, Instant now) {
		requireOpen(actor);
		boolean allowed = switch (kind) {
			case APPLICATION -> result == Outcome.APPROVED || result == Outcome.REJECTED || result == Outcome.FIXES_NEEDED;
			case PAPER_SIGNATURE -> result == Outcome.SIGNED || result == Outcome.COPY_REJECTED;
		};
		if (!allowed) {
			throw new ConflictException("invalid_review_decision", "Decision does not apply to this review");
		}
		if (explanation == null || explanation.isBlank()) {
			throw new InvalidFieldException("reason", "required", "A decision needs a reason");
		}
		return new Review(id, owner, kind, version + 1, actor.id(), result, explanation.strip(), now);
	}

}
