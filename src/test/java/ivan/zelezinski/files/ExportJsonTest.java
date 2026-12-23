package ivan.zelezinski.files;

import static org.junit.jupiter.api.Assertions.assertEquals;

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
				"{\"exportJobId\":\"job-1\",\"ascii\":\"@@\\n@@\",\"width\":2,\"height\":2,\"background\":\"dark\",\"algorithm\":\"brightness\",\"format\":\"png\",\"fileName\":\"sheet-ascii.png\"}");

		assertEquals("job-1", job.exportJobId());
		assertEquals("@@\n@@", job.ascii());
		assertEquals(2, job.width());
		assertEquals(2, job.height());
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
