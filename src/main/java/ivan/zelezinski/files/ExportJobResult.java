package ivan.zelezinski.files;

public record ExportJobResult(
		String exportJobId,
		String status,
		String contentType,
		String fileName,
		ExportProblem problem) {
}
