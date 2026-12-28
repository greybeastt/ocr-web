package com.custiva.hub.onboarding.infrastructure;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.UUID;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

import com.custiva.hub.onboarding.application.EvidenceStore;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(prefix = "custiva.evidence", name = { "directory", "key" })
class EncryptedDiskStore implements EvidenceStore {

	private static final int NONCE_SIZE = 12;
	private final SecureRandom random = new SecureRandom();
	private final Path directory;
	private final SecretKeySpec key;
	private final int version;

	EncryptedDiskStore(@Value("${custiva.evidence.directory}") Path directory,
			@Value("${custiva.evidence.key}") String encodedKey,
			@Value("${custiva.evidence.key-version:1}") int version) throws IOException {
		byte[] bytes = Base64.getDecoder().decode(encodedKey);
		if (bytes.length != 32 || version < 1 || directory.toString().isBlank()) {
			throw new IllegalArgumentException("Expected a private directory, 32-byte evidence key and positive version");
		}
		this.key = new SecretKeySpec(bytes, "AES");
		this.version = version;
		this.directory = Files.createDirectories(directory,
				PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rwx------")));
	}

	@Override
	public Reference save(byte[] content) throws IOException {
		Reference ref = new Reference(UUID.randomUUID(), version);
		byte[] nonce = new byte[NONCE_SIZE];
		random.nextBytes(nonce);
		byte[] encrypted = crypt(Cipher.ENCRYPT_MODE, ref, nonce, content);
		Path file = Files.createFile(directory.resolve(ref.id().toString()),
				PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")));
		try {
			Files.write(file, ByteBuffer.allocate(nonce.length + encrypted.length).put(nonce).put(encrypted).array());
			return ref;
		}
		catch (IOException failed) {
			Files.deleteIfExists(file);
			throw failed;
		}
	}

	@Override
	public void delete(Reference ref) throws IOException {
		Files.deleteIfExists(directory.resolve(ref.id().toString()));
	}

	@Override
	public byte[] read(Reference ref) throws IOException {
		if (ref.keyVersion() != version) {
			throw new IOException("Unknown evidence key version");
		}
		ByteBuffer file = ByteBuffer.wrap(Files.readAllBytes(directory.resolve(ref.id().toString())));
		if (file.remaining() < NONCE_SIZE + 16) {
			throw new IOException("Incomplete evidence");
		}
		byte[] nonce = new byte[NONCE_SIZE];
		file.get(nonce);
		byte[] ciphertext = new byte[file.remaining()];
		file.get(ciphertext);
		byte[] content = crypt(Cipher.DECRYPT_MODE, ref, nonce, ciphertext);
		System.getLogger(getClass().getName()).log(System.Logger.Level.INFO, "Evidence read {0}", ref.id());
		return content;
	}

	private byte[] crypt(int mode, Reference ref, byte[] nonce, byte[] data) throws IOException {
		try {
			Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
			cipher.init(mode, key, new GCMParameterSpec(128, nonce));
			cipher.updateAAD(ByteBuffer.allocate(20).putLong(ref.id().getMostSignificantBits())
				.putLong(ref.id().getLeastSignificantBits()).putInt(version).array());
			return cipher.doFinal(data);
		}
		catch (GeneralSecurityException failure) {
			throw new IOException("Evidence encryption or authentication failed", failure);
		}
	}

}
