package ivan.zelezinski.files;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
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

	static final String TOKEN = "test-internal-token";
	static final String ACCESS_TOKEN = "file-access-token";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private ExportFileStore store;

	@Test
	void missingExportReturnsProblemDetails() throws Exception {
		mockMvc.perform(get("/internal/exports/missing-job/file")
						.header("Accept-Language", "en")
						.header(InternalTokenInterceptor.HEADER, TOKEN)
						.header(JobAccessTokens.HEADER, ACCESS_TOKEN))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.title").value("Export not found"))
				.andExpect(jsonPath("$.detail").value("No export file exists for this id, or the file has expired."));
	}

	@Test
	void missingInternalTokenReturnsUnauthorized() throws Exception {
		mockMvc.perform(get("/internal/exports/missing-job/file").header("Accept-Language", "en"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.title").value("Unauthorized"))
				.andExpect(jsonPath("$.detail").value("The internal token is missing or invalid."));
	}

	@Test
	void wrongInternalTokenReturnsUnauthorized() throws Exception {
		mockMvc.perform(get("/internal/exports/missing-job/file")
						.header("Accept-Language", "en")
						.header(InternalTokenInterceptor.HEADER, "wrong-token"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.title").value("Unauthorized"))
				.andExpect(jsonPath("$.detail").value("The internal token is missing or invalid."));
	}

	@Test
	void deleteRemovesStoredFile() throws Exception {
		store.put(new StoredExportFile(
				"job-delete", new byte[] {1, 2, 3}, "image/png", "sheet.png", Instant.now(), ACCESS_TOKEN));
		mockMvc.perform(get("/internal/exports/job-delete/file")
						.header(InternalTokenInterceptor.HEADER, TOKEN)
						.header(JobAccessTokens.HEADER, ACCESS_TOKEN))
				.andExpect(status().isOk());
		mockMvc.perform(delete("/internal/exports/job-delete")
						.header(InternalTokenInterceptor.HEADER, TOKEN))
				.andExpect(status().isNoContent());
		mockMvc.perform(get("/internal/exports/job-delete/file")
						.header("Accept-Language", "en")
						.header(InternalTokenInterceptor.HEADER, TOKEN)
						.header(JobAccessTokens.HEADER, ACCESS_TOKEN))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.title").value("Export not found"));
		mockMvc.perform(delete("/internal/exports/missing-job")
						.header(InternalTokenInterceptor.HEADER, TOKEN))
				.andExpect(status().isNoContent());
	}

	@Test
	void deleteWithoutInternalTokenReturnsUnauthorized() throws Exception {
		mockMvc.perform(delete("/internal/exports/missing-job").header("Accept-Language", "en"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.title").value("Unauthorized"));
	}

	@Test
	void fileWithoutMatchingAccessTokenReturnsNotFound() throws Exception {
		String jobId = "token-job";
		store.put(new StoredExportFile(
				jobId, new byte[] {1, 2, 3}, "image/png", "sheet.png", Instant.now(), ACCESS_TOKEN));

		mockMvc.perform(get("/internal/exports/" + jobId + "/file")
						.header("Accept-Language", "en")
						.header(InternalTokenInterceptor.HEADER, TOKEN))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.title").value("Export not found"));
		mockMvc.perform(get("/internal/exports/" + jobId + "/file")
						.header("Accept-Language", "en")
						.header(InternalTokenInterceptor.HEADER, TOKEN)
						.header(JobAccessTokens.HEADER, "wrong-token"))
				.andExpect(status().isNotFound());
		mockMvc.perform(get("/internal/exports/" + jobId + "/file")
						.header("Accept-Language", "en")
						.header(InternalTokenInterceptor.HEADER, TOKEN)
						.header(JobAccessTokens.HEADER, ACCESS_TOKEN))
				.andExpect(status().isOk());
	}

}
