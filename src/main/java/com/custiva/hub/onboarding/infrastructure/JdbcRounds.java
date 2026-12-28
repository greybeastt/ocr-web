package com.custiva.hub.onboarding.infrastructure;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.custiva.hub.onboarding.application.Rounds;
import com.custiva.hub.onboarding.domain.Correction;
import com.custiva.hub.onboarding.domain.Review;
import com.custiva.hub.shared.domain.NotFoundException;
import com.custiva.hub.shared.domain.SellerId;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcRounds implements Rounds {

	private final JdbcClient jdbc;

	JdbcRounds(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	@Override
	public void add(SellerId seller, Round round, String operation, String key) {
		jdbc.sql("""
				insert into application_round(attempt,seller_id,queued_at,submitted_at,target_at,second_used,
				                              request_kind,request_key,request_version)
				values (?,?,?,?,?,?,?,?,?)
				""").params(round.attempt(), seller.value(), Timestamp.from(round.queuedAt()),
					Timestamp.from(round.submittedAt()), round.targetAt() == null ? null : Timestamp.from(round.targetAt()),
					round.secondUsed(), operation, key, round.requestVersion()).update();
	}

	@Override
	public Round get(UUID attempt) {
		return jdbc.sql("select * from application_round where attempt = ?").param(attempt)
			.query(JdbcRounds::round).optional()
			.orElseThrow(() -> new NotFoundException("NOT_FOUND", "Unknown review attempt."));
	}

	@Override
	public Optional<Round> receipt(SellerId seller, String operation, String key) {
		return jdbc.sql("select * from application_round where seller_id=? and request_kind=? and request_key=?")
			.params(seller.value(), operation, key).query(JdbcRounds::round).optional();
	}

	private static Round round(ResultSet rs, int row) throws SQLException {
		return new Round(UUID.fromString(rs.getString("attempt")), rs.getTimestamp("queued_at").toInstant(),
				rs.getTimestamp("submitted_at").toInstant(), target(rs), rs.getBoolean("second_used"),
				rs.getInt("request_version"), rs.getString("decision_key"));
	}

	private static Instant target(ResultSet rs) throws SQLException {
		Timestamp value = rs.getTimestamp("target_at");
		return value == null ? null : value.toInstant();
	}

	@Override
	public void finish(UUID id, String key, List<Correction> corrections) {
		jdbc.sql("update application_round set decision_key=? where attempt=?").params(key, id).update();
		for (var correction : corrections) {
			jdbc.sql("insert into application_correction(attempt,target,reason) values (?,?,?)")
				.params(id, correction.target(), correction.reason()).update();
		}
	}

	@Override
	public List<Correction> corrections(UUID id) {
		return jdbc.sql("select target,reason,addressed from application_correction where attempt=? order by target")
			.param(id).query((rs, i) -> new Correction(rs.getString(1), rs.getString(2), rs.getBoolean(3))).list();
	}

	@Override
	public void address(UUID id, String target) {
		jdbc.sql("update application_correction set addressed=true where attempt=? and target=?")
			.params(id, target).update();
	}

	@Override
	public List<Item> pending(UUID after, Review.Kind kind) {
		return jdbc.sql("""
				select a.attempt, a.queued_at, a.target_at, h.kind, h.version
				from application_round a
				join review_history h on h.attempt=a.attempt and h.version=(
				    select max(version) from review_history where attempt=a.attempt)
				where h.outcome='PENDING' and h.kind=coalesce(?,h.kind) and (? is null or
				    (a.queued_at, a.attempt) > (select queued_at, attempt from application_round where attempt=?))
				order by a.queued_at, a.attempt limit 26
				""").params(kind == null ? null : kind.name(), after, after).query((rs, i) -> new Item(UUID.fromString(rs.getString("attempt")),
					Review.Kind.valueOf(rs.getString("kind")), rs.getInt("version"), rs.getTimestamp("queued_at").toInstant(),
					target(rs))).list();
	}

	@Override
	public List<Decision> history(SellerId seller) {
		return jdbc.sql("""
				select attempt, outcome, reason, recorded_at from review_history
				where seller_id=? and outcome <> 'PENDING' order by recorded_at, attempt
				""").param(seller.value()).query((rs, i) -> new Decision(UUID.fromString(rs.getString("attempt")),
					Review.Outcome.valueOf(rs.getString("outcome")), rs.getString("reason"),
					rs.getTimestamp("recorded_at").toInstant())).list();
	}

}
