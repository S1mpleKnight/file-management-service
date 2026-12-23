package ivan.zelezinski.files;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ExportFileController {

	private final ExportFileStore store;

	public ExportFileController(ExportFileStore store) {
		this.store = store;
	}

	@GetMapping("/internal/exports/{exportJobId}/file")
	public ResponseEntity<byte[]> file(
			@PathVariable String exportJobId,
			@RequestHeader(name = JobAccessTokens.HEADER, required = false) String accessToken) {
		StoredExportFile stored = store.require(exportJobId, accessToken);
		ContentDisposition disposition = ContentDisposition.attachment()
				.filename(stored.fileName())
				.build();
		return ResponseEntity.ok()
				.header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
				.contentType(MediaType.parseMediaType(stored.contentType()))
				.body(stored.bytes());
	}

	@DeleteMapping("/internal/exports/{exportJobId}")
	public ResponseEntity<Void> delete(@PathVariable String exportJobId) {
		store.remove(exportJobId);
		return ResponseEntity.noContent().build();
	}

}
