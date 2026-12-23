package ivan.zelezinski.files;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class ExportFileApiTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private ExportFileStore store;

	@Test
	void missingExportReturnsProblemDetails() throws Exception {
		mockMvc.perform(get("/internal/exports/missing-job/file").header("Accept-Language", "en"))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.title").value("Export not found"))
				.andExpect(jsonPath("$.detail").value("No export file exists for this id, or the file has expired."));
	}

	@Test
	void fileWithoutMatchingAccessTokenReturnsNotFound() throws Exception {
		String jobId = "token-job";
		String accessToken = "file-access-token";
		store.put(new StoredExportFile(
				jobId, new byte[] {1, 2, 3}, "image/png", "sheet.png", Instant.now(), accessToken));

		mockMvc.perform(get("/internal/exports/" + jobId + "/file").header("Accept-Language", "en"))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.title").value("Export not found"));
		mockMvc.perform(get("/internal/exports/" + jobId + "/file")
						.header("Accept-Language", "en")
						.header(JobAccessTokens.HEADER, "wrong-token"))
				.andExpect(status().isNotFound());
		mockMvc.perform(get("/internal/exports/" + jobId + "/file")
						.header("Accept-Language", "en")
						.header(JobAccessTokens.HEADER, accessToken))
				.andExpect(status().isOk());
	}

}
