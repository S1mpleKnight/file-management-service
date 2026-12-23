package ivan.zelezinski.files;

import java.time.Instant;

public record StoredExportFile(
		String exportJobId,
		byte[] bytes,
		String contentType,
		String fileName,
		Instant storedAt,
		String accessToken) {
}
