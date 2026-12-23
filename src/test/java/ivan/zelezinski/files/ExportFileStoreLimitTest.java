package ivan.zelezinski.files;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class ExportFileStoreLimitTest {

	@Autowired
	private ExportFileStore store;

	@Test
	void storeRejectsFileAboveCap() {
		List<String> storedIds = new ArrayList<>();
		try {
			for (int i = 0; i < ExportFileStore.MAX_FILES; i++) {
				String id = UUID.randomUUID().toString();
				storedIds.add(id);
				store.put(new StoredExportFile(id, new byte[] {1}, "image/png", "sheet.png", Instant.now()));
			}
			String extraId = UUID.randomUUID().toString();
			assertThrows(
					ExportStoreFullException.class,
					() -> store.put(new StoredExportFile(extraId, new byte[] {1}, "image/png", "sheet.png", Instant.now())));
			assertTrue(store.find(storedIds.getFirst()).isPresent());
			store.remove(storedIds.getFirst());
			store.put(new StoredExportFile(extraId, new byte[] {1}, "image/png", "sheet.png", Instant.now()));
			assertTrue(store.find(extraId).isPresent());
			store.remove(extraId);
		} finally {
			Instant expired = Instant.now().minus(ExportFileStore.TTL).minusSeconds(1);
			for (String id : storedIds) {
				store.put(new StoredExportFile(id, new byte[] {1}, "image/png", "sheet.png", expired));
			}
			store.find(storedIds.getFirst());
		}
	}

}
