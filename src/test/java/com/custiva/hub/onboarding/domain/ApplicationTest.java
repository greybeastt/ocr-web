package com.custiva.hub.onboarding.domain;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.custiva.hub.shared.domain.ConflictException;
import com.custiva.hub.shared.domain.ForbiddenException;
import com.custiva.hub.shared.domain.InvalidFieldException;
import com.custiva.hub.shared.domain.SellerId;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ApplicationTest {

	private final Instant now = Instant.EPOCH;
	private final Application frontOnly = Application.draft().replace(Application.Side.FRONT, image(), List.of());
	private final Application submitted = frontOnly.replace(Application.Side.BACK, image(), List.of()).submit("one", now);
	private final Review pending = Review.start(submitted.attempt(), SellerId.newId(), Review.Kind.APPLICATION, now);
	private final Review.Operator operator = new Review.Operator(UUID.randomUUID(), Set.of(Review.Kind.APPLICATION), true);

	@Test
	void submissionRequiresBothSidesAndLocksImages() {
		assertThatThrownBy(() -> frontOnly.submit("one", now)).isInstanceOf(InvalidFieldException.class);
		assertThatThrownBy(() -> submitted.replace(Application.Side.BACK, image(), List.of()))
			.isInstanceOf(ConflictException.class);
	}

	@Test
	void onlyRequestedSidesCanChangeAndAllCorrectionsMustBeAddressed() {
		var decision = pending.decide(operator, Review.Outcome.FIXES_NEEDED, "Blurry", now);
		var returned = submitted.decided(decision);
		var fixes = List.of(new Correction("back", "Blurry", false));
		assertThatThrownBy(() -> returned.replace(Application.Side.FRONT, image(), fixes))
			.isInstanceOf(ConflictException.class);
		assertThatThrownBy(() -> returned.reopen(UUID.randomUUID(), "two", now, false, decision, false, fixes))
			.isInstanceOf(ConflictException.class);

		var corrected = returned.replace(Application.Side.BACK, image(), fixes);
		assertThat(corrected.front()).isEqualTo(submitted.front());
		var next = corrected.reopen(UUID.randomUUID(), "two", now, false, decision, false,
				List.of(new Correction("back", "Blurry", true)));
		assertThat(next.outcome()).isEqualTo(Review.Outcome.PENDING);
		assertThat(next.attempt()).isNotEqualTo(submitted.attempt());
		assertThat(corrected.reviewTarget(now)).isEqualTo(now.plus(Duration.ofHours(24)));
		assertThatThrownBy(() -> next.decided(decision)).isInstanceOf(ConflictException.class);
	}

	@Test
	void reconsiderationIsAvailableOnceStrictlyBeforeFourteenDays() {
		var decision = pending.decide(operator, Review.Outcome.REJECTED, "Ineligible", now);
		var rejected = submitted.decided(decision);
		var end = now.plus(Duration.ofDays(14));
		var before = end.minusSeconds(1);
		var next = rejected.reopen(UUID.randomUUID(), "two", before, true, decision, false, List.of());
		assertThat(next.outcome()).isEqualTo(Review.Outcome.PENDING);
		assertThat(rejected.reviewTarget(before)).isNull();
		assertThatThrownBy(() -> rejected.reopen(UUID.randomUUID(), "two", end, true, decision, false, List.of()))
			.isInstanceOf(ConflictException.class);
		assertThatThrownBy(() -> rejected.reopen(UUID.randomUUID(), "two", before, true, decision, true, List.of()))
			.isInstanceOf(ConflictException.class);
	}

	@Test
	void operatorsCannotReviewTheirOwnApplicationOrChangeAClosedDecision() {
		var owner = new Review.Operator(pending.owner().value(), operator.decisions(), true);
		assertThatThrownBy(() -> pending.decide(owner, Review.Outcome.APPROVED, "OK", now))
			.isInstanceOf(ForbiddenException.class);
		var approved = pending.decide(operator, Review.Outcome.APPROVED, "OK", now);
		assertThatThrownBy(() -> approved.decide(operator, Review.Outcome.REJECTED, "Changed", now))
			.isInstanceOf(ForbiddenException.class);
		assertThatThrownBy(() -> approved.requireEvidenceAccess(operator)).isInstanceOf(ForbiddenException.class);
	}

	private static Application.Image image() {
		return new Application.Image(UUID.randomUUID(), 1);
	}

}
