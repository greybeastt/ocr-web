package com.custiva.hub.onboarding.application;

import java.io.IOException;
import java.util.Optional;

import com.custiva.hub.onboarding.application.EvidenceStore.Reference;
import com.custiva.hub.onboarding.domain.Application.Image;
import com.custiva.hub.shared.domain.UnavailableException;

import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** Manage encrypted file lifetime alongside the enclosing registration or contract transaction. */
@Component
class EvidenceFiles {

	private final Optional<EvidenceStore> storage;

	EvidenceFiles(Optional<EvidenceStore> storage) {
		this.storage = storage;
	}

	byte[] read(Image image) {
		try {
			return storage.orElseThrow(EvidenceFiles::unavailable).read(reference(image));
		}
		catch (IOException failure) {
			throw unavailable();
		}
	}

	Image replace(Image old, byte[] bytes) {
		EvidenceStore store = storage.orElseThrow(EvidenceFiles::unavailable);
		try {
			Reference saved = bytes == null ? null : store.save(bytes);
			TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
				@Override
				public void afterCompletion(int result) {
					try {
						if (result == STATUS_COMMITTED && old != null) {
							store.delete(reference(old));
						}
						else if (result == STATUS_ROLLED_BACK && saved != null) {
							store.delete(saved);
						}
					}
					catch (IOException ex) {
						System.getLogger(EvidenceFiles.class.getName())
							.log(System.Logger.Level.WARNING, "Encrypted file cleanup failed");
					}
				}
			});
			return saved == null ? null : new Image(saved.id(), saved.keyVersion());
		}
		catch (IOException failure) {
			throw unavailable();
		}
	}

	private static Reference reference(Image image) {
		return new Reference(image.id(), image.keyVersion());
	}

	private static UnavailableException unavailable() {
		return new UnavailableException("STORAGE_UNAVAILABLE", "File storage is unavailable. Retry later.");
	}

}
