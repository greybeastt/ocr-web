package com.custiva.hub.legal.web;

import com.custiva.hub.legal.LegalDocument;
import com.custiva.hub.legal.LegalDocuments;
import com.custiva.hub.shared.domain.NotFoundException;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
class LegalDocumentController {

	private final LegalDocuments documents;

	LegalDocumentController(LegalDocuments documents) {
		this.documents = documents;
	}

	@GetMapping("/legal-documents/{type}")
	LegalDocument current(@PathVariable LegalDocument.Type type) {
		return documents.current(type)
			.orElseThrow(() -> new NotFoundException("NOT_FOUND", "This document has not been published."));
	}

}
