package com.custiva.hub.onboarding.domain;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.custiva.hub.shared.domain.ConflictException;
import com.custiva.hub.shared.domain.InvalidFieldException;

/** One application with a separate attempt for each review. Version follows the entire registration. */
public record Application(UUID id, int version, Image front, Image back, Instant submittedAt, String submissionKey,
		UUID attempt, Review.Outcome outcome) {

	public enum Side {
		FRONT, BACK
	}

	public record Image(UUID id, int keyVersion) {
	}

	public static Application draft() {
		return new Application(UUID.randomUUID(), 0, null, null, null, null, null, null);
	}

	public boolean submitted() {
		return submittedAt != null;
	}

	public void requireEditable() {
		if (submitted()) {
			throw new ConflictException("ONBOARDING_LOCKED", "The application has already been submitted.");
		}
	}

	public Image image(Side side) {
		return switch (side) {
			case FRONT -> front;
			case BACK -> back;
		};
	}

	private boolean readyToResubmit(List<Correction> fixes) {
		return outcome == Review.Outcome.FIXES_NEEDED && !fixes.isEmpty()
				&& fixes.stream().allMatch(Correction::addressed);
	}

	public String nextAction(List<Correction> fixes) {
		return switch (outcome) {
			case APPROVED -> "review_agreement";
			case REJECTED -> "view_rejection";
			case FIXES_NEEDED -> readyToResubmit(fixes) ? "resubmit" : "correct_application";
			default -> "check_status";
		};
	}

	public Application decided(Review decision) {
		if (outcome != Review.Outcome.PENDING || !attempt.equals(decision.id())) {
			throw new ConflictException("STALE_REVIEW", "Review is no longer pending.");
		}
		return new Application(id, version, front, back, submittedAt, submissionKey, attempt, decision.outcome());
	}

	/** Only a corrected submission carries a promised turnaround time. */
	public Instant reviewTarget(Instant submittedAgainAt) {
		return outcome == Review.Outcome.FIXES_NEEDED ? submittedAgainAt.plus(Duration.ofHours(24)) : null;
	}

	public static Instant deadline(Review review, boolean used) {
		return review.outcome() == Review.Outcome.REJECTED && !used
				? review.at().plus(Duration.ofDays(14)) : null;
	}

	public Application reopen(UUID next, String key, Instant now, boolean reconsider,
			Review review, boolean used, List<Correction> fixes) {
		if (reconsider) {
			Instant until = deadline(review, used);
			if (until == null || !now.isBefore(until)) {
				throw new ConflictException("REVIEW_UNAVAILABLE", "Second review is unavailable.");
			}
		}
		else if (!readyToResubmit(fixes)) {
			throw new ConflictException("NOT_READY", "Address all requested corrections before resubmitting.");
		}
		return new Application(id, version, front, back, now, key, next, Review.Outcome.PENDING);
	}

	public void requireCorrection(String target, List<Correction> fixes) {
		if (outcome != Review.Outcome.FIXES_NEEDED || fixes.stream().noneMatch(f -> f.target().equals(target))) {
			throw new ConflictException("ONBOARDING_LOCKED", "Only requested corrections can be changed.");
		}
	}

	public Application replace(Side side, Image image, List<Correction> fixes) {
		if (submitted()) {
			requireCorrection(side.name().toLowerCase(java.util.Locale.ROOT), fixes);
		}
		return new Application(id, version, side == Side.FRONT ? image : front, side == Side.BACK ? image : back,
				submittedAt, submissionKey, attempt, outcome);
	}

	public Application submit(String key, Instant now) {
		requireEditable();
		if (front == null || back == null) {
			throw new InvalidFieldException(front == null ? "front" : "back", "REQUIRED", "Upload both ID images.");
		}
		return new Application(id, version, front, back, now, key, id, Review.Outcome.PENDING);
	}

}
