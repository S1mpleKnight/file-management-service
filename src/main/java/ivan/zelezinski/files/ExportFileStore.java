package ivan.zelezinski.files;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

@Component
public class ExportFileStore {

	static final Duration TTL = Duration.ofMinutes(15);
	static final int MAX_FILES = 32;

	private final ConcurrentHashMap<String, StoredExportFile> files = new ConcurrentHashMap<>();

	synchronized void put(StoredExportFile file) {
		evictExpired();
		StoredExportFile existing = files.get(file.exportJobId());
		boolean incomingLive = file.storedAt().isAfter(Instant.now().minus(TTL));
		if (existing != null && incomingLive) {
			return;
		}
		if (!files.containsKey(file.exportJobId()) && files.size() >= MAX_FILES) {
			throw new ExportStoreFullException();
		}
		files.put(file.exportJobId(), file);
	}

	synchronized boolean canStore(String exportJobId) {
		evictExpired();
		return !files.containsKey(exportJobId) && files.size() < MAX_FILES;
	}

	synchronized Optional<StoredExportFile> find(String exportJobId) {
		evictExpired();
		return Optional.ofNullable(files.get(exportJobId));
	}

	StoredExportFile require(String exportJobId) {
		return find(exportJobId).orElseThrow(ExportFileNotFoundException::new);
	}

	private void evictExpired() {
		Instant cutoff = Instant.now().minus(TTL);
		files.entrySet().removeIf(entry -> entry.getValue().storedAt().isBefore(cutoff));
	}

}
