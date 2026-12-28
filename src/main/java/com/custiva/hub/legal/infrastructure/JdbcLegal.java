package com.custiva.hub.legal.infrastructure;

import java.sql.Timestamp;
import java.time.Clock;
import java.util.Optional;

import com.custiva.hub.legal.LegalDocument;
import com.custiva.hub.legal.LegalDocuments;
import com.custiva.hub.legal.TermsConsent;
import com.custiva.hub.shared.domain.InvalidFieldException;
import com.custiva.hub.shared.domain.SellerId;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcLegal implements LegalDocuments, TermsConsent {

	private final JdbcClient jdbc;

	private final Clock clock;

	JdbcLegal(JdbcClient jdbc, Clock clock) {
		this.jdbc = jdbc;
		this.clock = clock;
	}

	@Override
	public Optional<LegalDocument> current(LegalDocument.Type type) {
		return jdbc.sql("""
				select type, version, title, content_markdown, published_at from legal_document
				where type = ? and published_at <= ? order by published_at desc limit 1""")
			.params(type.name(), Timestamp.from(clock.instant()))
			.query((rs, row) -> new LegalDocument(LegalDocument.Type.valueOf(rs.getString("type")),
					rs.getString("version"), rs.getString("title"), rs.getString("content_markdown"),
					rs.getTimestamp("published_at").toInstant()))
			.optional();
	}

	@Override
	public void requireCurrent(String version) {
		if (version == null) {
			throw new InvalidFieldException("acceptedTermsVersion", "REQUIRED", "Accept the Seller Terms to continue.");
		}
		if (current(LegalDocument.Type.SELLER_TERMS).filter(terms -> terms.version().equals(version)).isEmpty()) {
			throw new InvalidFieldException("acceptedTermsVersion", "TERMS_OUTDATED",
					"This is not the current version of the Seller Terms.");
		}
	}

	@Override
	public void requirePrivacy(String version) {
		if (current(LegalDocument.Type.PRIVACY_POLICY).filter(doc -> doc.version().equals(version)).isEmpty()) {
			throw new InvalidFieldException("acknowledgedPrivacyVersion", "PRIVACY_REQUIRED",
					"Acknowledge the current privacy policy.");
		}
	}

	@Override
	public void acknowledgePrivacy(SellerId seller, String version) {
		jdbc.sql("insert into privacy_acknowledgement values (?, ?, ?) on conflict do nothing")
			.params(seller.value(), version, Timestamp.from(clock.instant())).update();
	}

	@Override
	public boolean currentFor(SellerId seller) {
		try {
			checkConsent(seller, null, null);
			return true;
		}
		catch (InvalidFieldException outdated) {
			return false;
		}
	}

	@Override
	public void checkConsent(SellerId seller, String terms, String privacy) {
		requireCurrent(terms != null ? terms : acceptedVersion(seller).orElse(null));
		requirePrivacy(privacy != null ? privacy : jdbc.sql("""
				select version from privacy_acknowledgement where seller_id = ?
				order by acknowledged_at desc limit 1""").param(seller.value()).query(String.class).optional().orElse(null));
	}

	@Override
	public void record(SellerId sellerId, String version) {
		jdbc.sql("""
				insert into terms_acceptance (seller_id, version, accepted_at) values (?, ?, ?)
				on conflict (seller_id, version) do nothing""")
			.params(sellerId.value(), version, Timestamp.from(clock.instant()))
			.update();
	}

	@Override
	public Optional<String> acceptedVersion(SellerId sellerId) {
		return jdbc.sql("select version from terms_acceptance where seller_id = ? order by accepted_at desc limit 1")
			.param(sellerId.value())
			.query(String.class)
			.optional();
	}

}
