package com.custiva.hub.legal;

import java.util.Optional;

import com.custiva.hub.shared.domain.SellerId;

/** Which Seller Terms version each seller agreed to. Every acceptance is kept. */
public interface TermsConsent {

	/**
	 * @throws com.custiva.hub.shared.domain.InvalidFieldException on {@code acceptedTermsVersion} when the version
	 * is missing or not the current one
	 */
	void requireCurrent(String version);

	boolean currentFor(SellerId seller);

	void requirePrivacy(String version);

	void acknowledgePrivacy(SellerId seller, String version);

	void checkConsent(SellerId seller, String terms, String privacy);

	void record(SellerId sellerId, String version);

	Optional<String> acceptedVersion(SellerId sellerId);

}
