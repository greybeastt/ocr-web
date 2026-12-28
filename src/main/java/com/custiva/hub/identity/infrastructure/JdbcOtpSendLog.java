package com.custiva.hub.identity.infrastructure;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;

import com.custiva.hub.identity.application.OtpSendLog;
import com.custiva.hub.identity.domain.EgyptianMobile;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcOtpSendLog implements OtpSendLog {

	private final JdbcClient jdbc;

	JdbcOtpSendLog(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	@Override
	public List<Instant> lockAndFindSince(EgyptianMobile phone, Instant since) {
		return jdbc.sql("select sent_at from otp_send where phone = ? and sent_at > ? order by sent_at desc")
			.params(phone.value(), Timestamp.from(since))
			.query((rs, row) -> rs.getTimestamp("sent_at").toInstant())
			.list();
	}

	@Override
	public void record(EgyptianMobile phone, Instant sentAt) {
		jdbc.sql("insert into otp_send (phone, sent_at) values (?, ?)")
			.params(phone.value(), Timestamp.from(sentAt))
			.update();
	}

}
