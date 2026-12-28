package com.custiva.hub.onboarding.application;

import java.io.IOException;
import java.util.UUID;

/** Private storage. Only pass references resolved from authorised records. */
public interface EvidenceStore {

	record Reference(UUID id, int keyVersion) {
	}

	Reference save(byte[] content) throws IOException;

	void delete(Reference reference) throws IOException;

	byte[] read(Reference reference) throws IOException;

}
