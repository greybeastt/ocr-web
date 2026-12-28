package com.custiva.hub.identity.infrastructure;

import java.time.Instant;
import java.util.UUID;

import com.custiva.hub.identity.domain.EgyptianMobile;
import com.custiva.hub.identity.domain.OtpChallenge;
import com.custiva.hub.identity.domain.OtpChannel;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity
@Table(name = "otp_challenge")
class OtpChallengeEntity {

	@Id
	private UUID id;

	private String phone;

	@Enumerated(EnumType.STRING)
	private OtpChallenge.Purpose purpose;

	private String acceptedTermsVersion;

	private String privacyVersion;

	@Enumerated(EnumType.STRING)
	private OtpChannel channel;

	private String codeHash;

	private int attemptsRemaining;

	private Instant expiresAt;

	private Instant resendAvailableAt;

	private boolean consumed;

	@Version
	private Integer version;

	protected OtpChallengeEntity() {
	}

	OtpChallengeEntity(UUID id) {
		this.id = id;
	}

	void copyFrom(OtpChallenge source) {
		phone = source.phone().value();
		purpose = source.purpose();
		acceptedTermsVersion = source.acceptedTermsVersion();
		privacyVersion = source.privacyVersion();
		channel = source.channel();
		codeHash = source.codeHash();
		attemptsRemaining = source.attemptsRemaining();
		expiresAt = source.expiresAt();
		resendAvailableAt = source.resendAvailableAt();
		consumed = source.consumed();
	}

	OtpChallenge toDomain() {
		return new OtpChallenge(id, new EgyptianMobile(phone), purpose, acceptedTermsVersion, privacyVersion, channel, codeHash,
				attemptsRemaining, expiresAt, resendAvailableAt, consumed);
	}

}
