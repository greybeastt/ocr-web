package com.custiva.hub;

import java.util.Set;
import java.util.UUID;

import com.custiva.hub.onboarding.application.ReviewService;
import com.custiva.hub.onboarding.domain.Review;
import com.custiva.hub.onboarding.domain.ReviewHistory;
import com.custiva.hub.shared.domain.ConflictException;
import com.custiva.hub.shared.domain.ForbiddenException;
import com.custiva.hub.shared.domain.SellerId;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

import static com.custiva.hub.onboarding.domain.Review.Kind.APPLICATION;
import static com.custiva.hub.onboarding.domain.Review.Kind.PAPER_SIGNATURE;
import static com.custiva.hub.onboarding.domain.Review.Outcome.APPROVED;
import static com.custiva.hub.onboarding.domain.Review.Outcome.COPY_REJECTED;
import static com.custiva.hub.onboarding.domain.Review.Outcome.PENDING;
import static com.custiva.hub.onboarding.domain.Review.Outcome.REJECTED;
import static com.custiva.hub.onboarding.domain.Review.Outcome.SIGNED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@ApiTest
class ReviewServiceTest {

	@Autowired
	ReviewService reviews;
	@Autowired
	ReviewHistory history;
	@Autowired
	JdbcClient jdbc;

	private final SellerId seller = SellerId.newId();
	private final UUID attempt = UUID.randomUUID();
	private final Review.Operator reviewer = new Review.Operator(UUID.randomUUID(), Set.of(APPLICATION), true);

	@Test
	void retainsOneDecisionAndSeparatePaperOutcome() {
		reviews.start(attempt, seller, APPLICATION);
		assertThat(reviews.status(attempt, seller).outcome()).isEqualTo(PENDING);
		assertThatThrownBy(() -> reviews.status(attempt, SellerId.newId())).isInstanceOf(ForbiddenException.class);
		Review pending = history.current(attempt);
		assertThatThrownBy(() -> pending.decide(reviewer, SIGNED, "Wrong kind", pending.at()))
			.isInstanceOf(ConflictException.class);
		var decision = pending.decide(reviewer, APPROVED, "Verified", pending.at());
		history.append(decision);
		assertThatThrownBy(() -> history.append(pending.decide(reviewer, REJECTED, "Concurrent", pending.at())))
			.isInstanceOf(ConflictException.class);
		assertThat(jdbc.sql("select count(*) from review_history where attempt = ?").param(attempt)
			.query(Integer.class).single()).isEqualTo(2);

		UUID paper = UUID.randomUUID();
		reviews.start(paper, seller, PAPER_SIGNATURE);
		var check = history.current(paper);
		assertThatThrownBy(() -> check.requireOpen(reviewer)).isInstanceOf(ForbiddenException.class);
		var signer = new Review.Operator(UUID.randomUUID(), Set.of(PAPER_SIGNATURE), false);
		history.append(check.decide(signer, COPY_REJECTED, "Missing page", check.at()));
		assertThat(reviews.status(paper, seller).reason()).isEqualTo("Missing page");
		assertThat(reviews.status(attempt, seller).outcome()).isEqualTo(APPROVED);
	}

	@Test
	void existingAssignmentDoesNotRestrictPendingCasesOrGrantEvidenceAccess() {
		var old = new Review(attempt, seller, APPLICATION, 2, UUID.randomUUID(), PENDING, null, java.time.Instant.EPOCH);
		var self = new Review.Operator(seller.value(), Set.of(APPLICATION), true);
		var revoked = new Review.Operator(old.reviewer(), Set.of(), true);
		var noFiles = new Review.Operator(UUID.randomUUID(), Set.of(APPLICATION), false);
		assertThatThrownBy(() -> old.requireOpen(self)).isInstanceOf(ForbiddenException.class);
		assertThatThrownBy(() -> old.requireEvidenceAccess(revoked)).isInstanceOf(ForbiddenException.class);
		assertThatThrownBy(() -> old.decide(revoked, APPROVED, "Revoked", old.at())).isInstanceOf(ForbiddenException.class);
		old.requireOpen(noFiles);
		assertThatThrownBy(() -> old.requireEvidenceAccess(noFiles)).isInstanceOf(ForbiddenException.class);
		old.requireEvidenceAccess(reviewer);
		var decided = old.decide(reviewer, APPROVED, "Verified", old.at());
		assertThat(decided.reviewer()).isEqualTo(reviewer.id());
		assertThatThrownBy(() -> decided.requireEvidenceAccess(reviewer)).isInstanceOf(ForbiddenException.class);
	}
}
