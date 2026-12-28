package com.custiva.hub.identity.application;

/** Generates codes and hashes them for storage. */
public interface OtpCodes {

	String generate();

	String hash(String code);

}
