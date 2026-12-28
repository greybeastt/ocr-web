package com.custiva.hub.onboarding.web;

import java.io.ByteArrayInputStream;
import java.io.IOException;

import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;

import com.custiva.hub.shared.domain.FileTooLargeException;
import com.custiva.hub.shared.domain.InvalidFieldException;
import com.custiva.hub.shared.domain.UnsupportedFileException;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.unit.DataSize;
import org.springframework.web.multipart.MultipartFile;

@Component
class IdImageValidator {

	private final long limit;

	IdImageValidator(@Value("${CUSTIVA_ID_IMAGE_LIMIT:5MB}") DataSize limit) {
		this.limit = limit.toBytes();
	}

	// Validate pixels in memory. ImageIO's default input stream may cache plaintext on disk.
	byte[] read(MultipartFile file) throws IOException {
		if (file == null || file.isEmpty()) {
			throw new InvalidFieldException("file", "REQUIRED", "Choose an ID image.");
		}
		if (file.getSize() > limit) {
			throw oversized();
		}
		byte[] bytes = file.getBytes();
		return validate(bytes);
	}

	static byte[] validate(byte[] bytes) {
		try (var input = new MemoryCacheImageInputStream(new ByteArrayInputStream(bytes))) {
			var readers = ImageIO.getImageReaders(input);
			if (!readers.hasNext()) {
				throw unsupported();
			}
			var reader = readers.next();
			try {
				String format = reader.getFormatName();
				if (!format.equalsIgnoreCase("JPEG") && !format.equalsIgnoreCase("PNG")) {
					throw unsupported();
				}
				reader.setInput(input, true, true);
				if ((long) reader.getWidth(0) * reader.getHeight(0) > 16_000_000) {
					throw oversized();
				}
				reader.addIIOReadWarningListener((source, warning) -> {
					throw unsupported();
				});
				reader.read(0);
				return bytes;
			}
			finally {
				reader.dispose();
			}
		}
		catch (IOException | IllegalArgumentException ex) {
			throw unsupported();
		}
	}

	private static FileTooLargeException oversized() {
		return new FileTooLargeException("Image exceeds the size or pixel limit.");
	}

	private static UnsupportedFileException unsupported() {
		return new UnsupportedFileException("Choose a readable JPEG or PNG.");
	}

}
