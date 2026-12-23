package ivan.zelezinski.files;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class ExportJsonTest {

	@Autowired
	private ExportJson exportJson;

	@Test
	void readsMultilineAsciiJob() {
		ExportJob job = exportJson.readJob(
				"{\"exportJobId\":\"job-1\",\"ascii\":\"@@\\n@@\",\"width\":2,\"height\":2,\"background\":\"dark\",\"algorithm\":\"brightness\",\"format\":\"png\",\"fileName\":\"sheet-ascii.png\",\"createdAt\":\"2026-12-24T00:00:00Z\",\"accessToken\":\"job-token\"}");

		assertEquals("job-1", job.exportJobId());
		assertEquals("@@\n@@", job.ascii());
		assertEquals(2, job.width());
		assertEquals(2, job.height());
		assertEquals(Instant.parse("2026-12-24T00:00:00Z"), job.createdAt());
		assertEquals("job-token", job.accessToken());
	}

	@Test
	void readsCreatedAtWhenPresent() {
		ExportJob job = exportJson.readJob(
				"{\"exportJobId\":\"job-1\",\"ascii\":\"@@\",\"width\":2,\"height\":1,\"background\":\"dark\",\"algorithm\":\"brightness\",\"format\":\"png\",\"fileName\":\"sheet-ascii.png\",\"createdAt\":\"2026-12-24T00:00:00Z\"}");

		assertEquals("2026-12-24T00:00:00Z", job.createdAt().toString());
	}

	@Test
	void readsExportJobIdFromTruncatedJson() {
		assertEquals(
				"job-1",
				exportJson.readExportJobId("{\"exportJobId\":\"job-1\",\"ascii\":\"@@\"").orElseThrow());
	}

	@Test
	void readsExportJobIdWhenJobFieldsHaveWrongTypes() {
		assertEquals(
				"job-1",
				exportJson.readExportJobId("{\"exportJobId\":\"job-1\",\"width\":\"nope\"}").orElseThrow());
	}

}
