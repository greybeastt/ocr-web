package com.custiva.hub.onboarding.web;

import java.io.IOException;
import java.util.Arrays;

import com.custiva.hub.onboarding.application.ContractService;
import com.custiva.hub.shared.domain.FileTooLargeException;
import com.custiva.hub.shared.domain.InvalidFieldException;
import com.custiva.hub.shared.domain.UnsupportedFileException;
import org.apache.pdfbox.Loader;

import org.springframework.web.multipart.MultipartFile;

final class PaperUpload {

	static ContractService.Upload read(MultipartFile file) throws IOException {
		if (file == null || file.isEmpty()) {
			throw new InvalidFieldException("file", "REQUIRED", "Choose a signed copy.");
		}
		if (file.getSize() > 10_000_000) {
			throw new FileTooLargeException("Maximum paper copy size is 10 MB.");
		}
		String name = file.getOriginalFilename();
		name = name == null ? "" : name.replace('\\', '/').replaceAll("\\p{Cntrl}", "");
		name = name.substring(name.lastIndexOf('/') + 1);
		if (name.isBlank() || name.length() > 255) {
			name = "signed-copy";
		}
		byte[] bytes = file.getBytes();
		if (Arrays.equals(Arrays.copyOf(bytes, 5), new byte[] { '%', 'P', 'D', 'F', '-' })) {
			try (var pdf = Loader.loadPDF(bytes)) {
				if (!pdf.isEncrypted() && pdf.getNumberOfPages() > 0) {
					return new ContractService.Upload(name, "application/pdf", bytes, pdf.getNumberOfPages());
				}
			}
			catch (IOException ex) {
				throw invalid();
			}
			throw invalid();
		}
		IdImageValidator.validate(bytes);
		return new ContractService.Upload(name, bytes[0] == (byte) 0xff ? "image/jpeg" : "image/png", bytes, 1);
	}

	private static UnsupportedFileException invalid() {
		return new UnsupportedFileException("Choose a readable unencrypted PDF.");
	}

}
