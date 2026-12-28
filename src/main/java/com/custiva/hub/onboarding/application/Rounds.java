package com.custiva.hub.onboarding.application;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.custiva.hub.onboarding.domain.Correction;
import com.custiva.hub.onboarding.domain.Review;
import com.custiva.hub.shared.domain.SellerId;

/** One row per seller submission, including corrections and reconsideration requests. */
public interface Rounds {

	record Round(UUID attempt, Instant queuedAt, Instant submittedAt, Instant targetAt, boolean secondUsed,
			int requestVersion, String decisionKey) {
	}

	record Item(UUID id, Review.Kind kind, int version, Instant queuedAt, Instant targetAt) {
	}

	record Decision(UUID attempt, Review.Outcome outcome, String reason, Instant decidedAt) {
	}

	void add(SellerId seller, Round round, String operation, String key);

	Round get(UUID attempt);

	Optional<Round> receipt(SellerId seller, String operation, String key);

	void finish(UUID id, String key, List<Correction> corrections);

	List<Correction> corrections(UUID id);

	void address(UUID id, String target);

	List<Item> pending(UUID after, Review.Kind kind);

	List<Decision> history(SellerId seller);

}
