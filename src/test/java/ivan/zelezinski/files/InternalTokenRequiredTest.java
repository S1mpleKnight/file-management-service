package ivan.zelezinski.files;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = "ascii.internal.token=")
@AutoConfigureMockMvc
class InternalTokenRequiredTest {

	@Autowired
	private MockMvc mockMvc;

	@Test
	void blankConfiguredTokenRejectsInternalRequests() throws Exception {
		mockMvc.perform(get("/internal/exports/missing-job/file")
						.header("Accept-Language", "en")
						.header(InternalTokenInterceptor.HEADER, "any-token"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.title").value("Unauthorized"));
	}

}
