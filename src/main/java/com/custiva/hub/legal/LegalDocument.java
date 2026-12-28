package com.custiva.hub.legal;

import java.time.Instant;

public record LegalDocument(Type type, String version, String title, String contentMarkdown, Instant publishedAt) {

	public enum Type {

		SELLER_TERMS, PRIVACY_POLICY

	}

}
