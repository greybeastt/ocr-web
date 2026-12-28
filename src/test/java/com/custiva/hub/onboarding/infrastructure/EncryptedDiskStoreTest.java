package com.custiva.hub.onboarding.infrastructure;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;

import com.custiva.hub.onboarding.application.EvidenceStore.Reference;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EncryptedDiskStoreTest {

	@Test
	void onlyAuthenticFilesCanBeRead(@TempDir Path directory) throws IOException {
		String key = Base64.getEncoder().encodeToString(new byte[32]);
		var store = new EncryptedDiskStore(directory, key, 3);
		byte[] content = "synthetic document only".getBytes();
		var first = store.save(content);
		var second = store.save(content);
		Path path = directory.resolve(first.id().toString());
		byte[] encrypted = Files.readAllBytes(path);
		assertThat(new String(encrypted, StandardCharsets.ISO_8859_1)).doesNotContain("synthetic document only");
		assertThat(encrypted).isNotEqualTo(Files.readAllBytes(directory.resolve(second.id().toString())));
		assertThat(new EncryptedDiskStore(directory, key, 3).read(first)).isEqualTo(content);
		assertThatThrownBy(() -> store.read(new Reference(first.id(), 1))).isInstanceOf(IOException.class);

		Files.write(path, Files.readAllBytes(directory.resolve(second.id().toString())));
		assertThatThrownBy(() -> store.read(first)).isInstanceOf(IOException.class);
		encrypted[15] ^= 1;
		Files.write(path, encrypted);
		assertThatThrownBy(() -> store.read(first)).isInstanceOf(IOException.class);
		Files.write(path, new byte[1]);
		assertThatThrownBy(() -> store.read(first)).isInstanceOf(IOException.class);
		assertThat(store.read(second)).isEqualTo(content);
	}

	@Test
	void storageRequiresExplicitConfiguration(@TempDir Path directory) {
		var context = new ApplicationContextRunner().withUserConfiguration(EncryptedDiskStore.class)
			.withPropertyValues("custiva.evidence.directory=" + directory);
		context.run(app -> assertThat(app).doesNotHaveBean(EncryptedDiskStore.class));
		context.withPropertyValues("custiva.evidence.key=" + Base64.getEncoder().encodeToString(new byte[32]))
			.run(app -> assertThat(app).hasSingleBean(EncryptedDiskStore.class));
	}

	@Test
	void refusesAnInvalidKey(@TempDir Path directory) {
		assertThatThrownBy(() -> new EncryptedDiskStore(directory, "AAAA", 1))
			.isInstanceOf(IllegalArgumentException.class);
	}

}
