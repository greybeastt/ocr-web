package com.custiva.hub.onboarding.infrastructure;

import java.sql.Timestamp;
import java.time.Clock;
import java.util.Optional;

import com.custiva.hub.onboarding.domain.Contract;
import com.custiva.hub.onboarding.domain.Contracts;
import com.custiva.hub.shared.domain.SellerId;
import com.custiva.hub.shared.domain.UnavailableException;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcContracts implements Contracts {

	private final JdbcClient jdbc;
	private final Clock clock;
	private final JsonMapper json = JsonMapper.builder().build();

	JdbcContracts(JdbcClient jdbc, Clock clock) {
		this.jdbc = jdbc;
		this.clock = clock;
	}

	@Override
	public Contract current(SellerId owner) {
		return jdbc.sql("select snapshot from contract_history where seller_id=? order by version desc limit 1")
			.param(owner.value()).query(String.class).optional().map(s -> json.readValue(s, Contract.class))
			.orElseGet(this::initial);
	}

	private Contract initial() {
		return jdbc.sql("select * from agreement_template where published_at<=? order by published_at desc limit 1")
			.param(Timestamp.from(clock.instant())).query((rs, row) -> Contract.ready(new Contract.Text(
					rs.getString("version"), rs.getString("agreement"), rs.getString("refund_version"),
					rs.getString("refund_annex"), rs.getString("offers_version"), rs.getString("offers_annex"))))
			.optional().orElseThrow(() -> new UnavailableException("NO_AGREEMENT", "Agreement not published."));
	}

	@Override
	public Optional<Contract> replay(SellerId owner, String command, String key) {
		return jdbc.sql("select snapshot from contract_history where seller_id=? and command=? and request_key=?")
			.params(owner.value(), command, key).query(String.class).optional().map(s -> json.readValue(s, Contract.class));
	}

	@Override
	public void append(SellerId owner, Contract contract, String command, String key) {
		jdbc.sql("""
				insert into contract_history(seller_id,version,snapshot,command,request_key,recorded_at)
				values (?,?,?,?,?,?)
				""").params(owner.value(), contract.version(), json.writeValueAsString(contract), command, key,
					Timestamp.from(clock.instant())).update();
	}

}
