package com.custiva.hub.onboarding.infrastructure;

import java.sql.Timestamp;
import java.util.UUID;

import com.custiva.hub.onboarding.domain.Review;
import com.custiva.hub.onboarding.domain.ReviewHistory;
import com.custiva.hub.shared.domain.ConflictException;
import com.custiva.hub.shared.domain.NotFoundException;
import com.custiva.hub.shared.domain.SellerId;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcReviewHistory implements ReviewHistory {

	private final JdbcClient jdbc;

	JdbcReviewHistory(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	@Override
	public void append(Review review) {
		int added = jdbc.sql("""
				insert into review_history (attempt, version, seller_id, kind, reviewer, outcome, reason, recorded_at)
				values (?, ?, ?, ?, ?, ?, ?, ?) on conflict (attempt, version) do nothing
				""")
			.params(review.id(), review.version(), review.owner().value(), review.kind().name(), review.reviewer(),
					review.outcome().name(), review.reason(), Timestamp.from(review.at()))
			.update();
		if (added == 0) {
			throw new ConflictException("stale_review", "Reload the current review");
		}
	}

	@Override
	public Review current(UUID attempt) {
		return jdbc.sql("select * from review_history where attempt = ? order by version desc limit 1")
			.param(attempt)
			.query((rs, row) -> new Review(attempt, new SellerId(UUID.fromString(rs.getString("seller_id"))),
					Review.Kind.valueOf(rs.getString("kind")), rs.getInt("version"),
					rs.getString("reviewer") == null ? null : UUID.fromString(rs.getString("reviewer")),
					Review.Outcome.valueOf(rs.getString("outcome")), rs.getString("reason"),
					rs.getTimestamp("recorded_at").toInstant()))
			.optional()
			.orElseThrow(() -> new NotFoundException("review_missing", "Review does not exist"));
	}

}
