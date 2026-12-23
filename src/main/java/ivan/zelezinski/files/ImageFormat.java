package ivan.zelezinski.files;

import java.nio.charset.StandardCharsets;
import java.util.Optional;

public final class ImageFormat {

	private ImageFormat() {
	}

	public static Optional<ExportFormat> detect(byte[] bytes) {
		if (isJpeg(bytes)) {
			return Optional.of(ExportFormat.JPEG);
		}
		if (isPng(bytes)) {
			return Optional.of(ExportFormat.PNG);
		}
		if (isGif(bytes)) {
			return Optional.of(ExportFormat.GIF);
		}
		if (isBmp(bytes)) {
			return Optional.of(ExportFormat.BMP);
		}
		if (isTiff(bytes)) {
			return Optional.of(ExportFormat.TIFF);
		}
		if (isWebp(bytes)) {
			return Optional.of(ExportFormat.WEBP);
		}
		return Optional.empty();
	}

	private static boolean isJpeg(byte[] bytes) {
		return bytes.length >= 3
				&& (bytes[0] & 0xff) == 0xff
				&& (bytes[1] & 0xff) == 0xd8
				&& (bytes[2] & 0xff) == 0xff;
	}

	private static boolean isPng(byte[] bytes) {
		return bytes.length >= 8
				&& (bytes[0] & 0xff) == 0x89
				&& bytes[1] == 0x50
				&& bytes[2] == 0x4e
				&& bytes[3] == 0x47
				&& bytes[4] == 0x0d
				&& bytes[5] == 0x0a
				&& bytes[6] == 0x1a
				&& bytes[7] == 0x0a;
	}

	private static boolean isGif(byte[] bytes) {
		if (bytes.length < 6) {
			return false;
		}
		String header = new String(bytes, 0, 6, StandardCharsets.US_ASCII);
		return "GIF87a".equals(header) || "GIF89a".equals(header);
	}

	private static boolean isBmp(byte[] bytes) {
		return bytes.length >= 2 && bytes[0] == 'B' && bytes[1] == 'M';
	}

	private static boolean isTiff(byte[] bytes) {
		if (bytes.length < 4) {
			return false;
		}
		boolean littleEndian = bytes[0] == 'I' && bytes[1] == 'I' && bytes[2] == 42 && bytes[3] == 0;
		boolean bigEndian = bytes[0] == 'M' && bytes[1] == 'M' && bytes[2] == 0 && bytes[3] == 42;
		return littleEndian || bigEndian;
	}

	private static boolean isWebp(byte[] bytes) {
		return bytes.length >= 12
				&& bytes[0] == 'R'
				&& bytes[1] == 'I'
				&& bytes[2] == 'F'
				&& bytes[3] == 'F'
				&& bytes[8] == 'W'
				&& bytes[9] == 'E'
				&& bytes[10] == 'B'
				&& bytes[11] == 'P';
	}

}
