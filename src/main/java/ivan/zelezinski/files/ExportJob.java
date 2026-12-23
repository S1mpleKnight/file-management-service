package ivan.zelezinski.files;

import java.time.Instant;

public record ExportJob(
		String exportJobId,
		String ascii,
		int width,
		int height,
		String background,
		String algorithm,
		String format,
		String fileName,
		Instant createdAt,
		String accessToken) {
}
