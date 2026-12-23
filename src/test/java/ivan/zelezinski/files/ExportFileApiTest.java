package ivan.zelezinski.files;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class ExportFileApiTest {

	static final String TOKEN = "test-internal-token";

	@Autowired
	private MockMvc mockMvc;

	@Test
	void missingExportReturnsProblemDetails() throws Exception {
		mockMvc.perform(get("/internal/exports/missing-job/file")
						.header("Accept-Language", "en")
						.header(InternalTokenInterceptor.HEADER, TOKEN))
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

}
