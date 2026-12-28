package com.custiva.hub.identity.application;

import java.time.Instant;
import java.util.List;

import com.custiva.hub.identity.domain.EgyptianMobile;

/** When codes were sent to each phone, across all challenges. */
public interface OtpSendLog {

	/** Newest first. Locks the phone until the transaction ends, so parallel requests cannot both pass a limit. */
	List<Instant> lockAndFindSince(EgyptianMobile phone, Instant since);

	void record(EgyptianMobile phone, Instant sentAt);

}
