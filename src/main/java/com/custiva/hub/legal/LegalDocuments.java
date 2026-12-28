package com.custiva.hub.legal;

import java.util.Optional;

public interface LegalDocuments {

	/** The most recently published version. Documents dated in the future are not current yet. */
	Optional<LegalDocument> current(LegalDocument.Type type);

}
