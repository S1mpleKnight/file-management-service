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
	static final long MAX_STORED_BYTES = 128L * 1024 * 1024;

	private final ConcurrentHashMap<String, StoredExportFile> files = new ConcurrentHashMap<>();

	synchronized void put(StoredExportFile file) {
		evictExpired();
		StoredExportFile existing = files.get(file.exportJobId());
		boolean incomingLive = file.storedAt().isAfter(Instant.now().minus(TTL));
		if (existing != null && incomingLive) {
			return;
		}
		if (existing == null && files.size() >= MAX_FILES) {
			throw new ExportStoreFullException();
		}
		long current = storedBytes();
		if (existing != null) {
			current -= fileBytes(existing);
		}
		if (current > MAX_STORED_BYTES - fileBytes(file)) {
			throw new ExportStoreFullException();
		}
		files.put(file.exportJobId(), file);
	}

	synchronized boolean canStore(String exportJobId) {
		evictExpired();
		return !files.containsKey(exportJobId) && files.size() < MAX_FILES && storedBytes() < MAX_STORED_BYTES;
	}

	synchronized Optional<StoredExportFile> find(String exportJobId) {
		evictExpired();
		return Optional.ofNullable(files.get(exportJobId));
	}

	StoredExportFile require(String exportJobId, String accessToken) {
		StoredExportFile stored = find(exportJobId).orElseThrow(ExportFileNotFoundException::new);
		if (!JobAccessTokens.matches(stored.accessToken(), accessToken)) {
			throw new ExportFileNotFoundException();
		}
		return stored;
	}

	synchronized void remove(String exportJobId) {
		files.remove(exportJobId);
	}

	private void evictExpired() {
		Instant cutoff = Instant.now().minus(TTL);
		files.entrySet().removeIf(entry -> entry.getValue().storedAt().isBefore(cutoff));
	}

	private long storedBytes() {
		long total = 0;
		for (StoredExportFile file : files.values()) {
			total += fileBytes(file);
		}
		return total;
	}

	private static int fileBytes(StoredExportFile file) {
		return Optional.ofNullable(file).map(StoredExportFile::bytes).map(bytes -> bytes.length).orElse(0);
	}

}
