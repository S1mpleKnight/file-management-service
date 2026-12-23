package ivan.zelezinski.files;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.json.JsonParser;
import org.springframework.boot.json.JsonParserFactory;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.kafka.test.utils.KafkaTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest(properties = {
		"spring.kafka.listener.auto-startup=true",
		"spring.kafka.consumer.group-id=file-management-export-kafka-test"
})
@AutoConfigureMockMvc
@EmbeddedKafka(topics = { "ascii.export.jobs", "ascii.export.results" }, partitions = 1)
class ExportJobKafkaTest {

	private static final JsonParser JSON = JsonParserFactory.getJsonParser();
	private static final String HMAC_SECRET = "test-export-hmac-secret-32bytes!!";
	private static final String JOB_TOKEN = "job-token";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private KafkaTemplate<String, String> kafkaTemplate;

	@Autowired
	private EmbeddedKafkaBroker embeddedKafka;

	@Autowired
	private ExportFileStore store;

	@Test
	void healthReturnsOkAfterExportListenerJoins() throws Exception {
		Instant deadline = Instant.now().plus(Duration.ofSeconds(20));
		while (Instant.now().isBefore(deadline)) {
			MvcResult health = mockMvc.perform(get("/health")).andReturn();
			if (health.getResponse().getStatus() == 200) {
				mockMvc.perform(get("/health")).andExpect(status().isOk());
				return;
			}
			Thread.sleep(50);
		}
		throw new AssertionError("Export listener did not become ready");
	}

	@Test
	void kafkaJobRasterizesAsciiSheetAndServesFile() throws Exception {
		String jobId = UUID.randomUUID().toString();
		String accessToken = "export-access-token";
		String payload = jobPayload(jobId, "png", "sheet-ascii.png", Instant.now(), accessToken);

		try (Consumer<String, String> consumer = resultsConsumer()) {
			embeddedKafka.consumeFromAnEmbeddedTopic(consumer, "ascii.export.results");
			sendSignedJob(jobId, payload);

			Map<String, Object> result = awaitResult(consumer, jobId);
			assertEquals("SUCCEEDED", result.get("status"));
			assertEquals("image/png", result.get("contentType"));
			assertEquals("sheet-ascii.png", result.get("fileName"));

			MvcResult file = awaitFile(jobId, accessToken);
			assertEquals("image/png", file.getResponse().getContentType());
			assertEquals(
					"attachment; filename=\"sheet-ascii.png\"",
					file.getResponse().getHeader(HttpHeaders.CONTENT_DISPOSITION));
			byte[] body = file.getResponse().getContentAsByteArray();
			assertEquals(ExportFormat.PNG, ImageFormat.detect(body).orElseThrow());
			assertTrue(body.length > 0);
		}
	}

	@Test
	void fullStorePublishesConflictAndKeepsExistingFile() throws Exception {
		String keptId = UUID.randomUUID().toString();
		List<String> storedIds = new ArrayList<>();
		storedIds.add(keptId);
		store.put(new StoredExportFile(keptId, new byte[] {1, 2, 3}, "image/png", "kept.png", Instant.now(), "kept-token"));
		for (int i = 1; i < ExportFileStore.MAX_FILES; i++) {
			String id = UUID.randomUUID().toString();
			storedIds.add(id);
			store.put(new StoredExportFile(id, new byte[] {1}, "image/png", "sheet.png", Instant.now(), "token"));
		}

		String jobId = UUID.randomUUID().toString();
		String payload = jobPayload(jobId, "png", "sheet-ascii.png", Instant.now(), JOB_TOKEN);

		try (Consumer<String, String> consumer = resultsConsumer()) {
			embeddedKafka.consumeFromAnEmbeddedTopic(consumer, "ascii.export.results");
			sendSignedJob(jobId, payload);

			Map<String, Object> result = awaitResult(consumer, jobId);
			assertEquals("FAILED", result.get("status"));
			assertNotNull(result.get("problem"));
			@SuppressWarnings("unchecked")
			Map<String, Object> problem = (Map<String, Object>) result.get("problem");
			assertEquals("Store full", problem.get("title"));
			assertEquals(409, ((Number) problem.get("status")).intValue());

			mockMvc.perform(get("/internal/exports/" + keptId + "/file")
							.header(InternalTokenInterceptor.HEADER, ExportFileApiTest.TOKEN)
							.header(JobAccessTokens.HEADER, "kept-token"))
					.andExpect(status().isOk());
			mockMvc.perform(get("/internal/exports/" + jobId + "/file")
							.header(InternalTokenInterceptor.HEADER, ExportFileApiTest.TOKEN)
							.header(JobAccessTokens.HEADER, JOB_TOKEN))
					.andExpect(status().isNotFound());
		} finally {
			Instant expired = Instant.now().minus(ExportFileStore.TTL).minusSeconds(1);
			for (String id : storedIds) {
				store.put(new StoredExportFile(id, new byte[] {1}, "image/png", "sheet.png", expired, "token"));
			}
			store.find(keptId);
		}
	}

	@Test
	void expiredExportJobIsSkippedAndDoesNotStoreFile() throws Exception {
		String expiredId = UUID.randomUUID().toString();
		String liveId = UUID.randomUUID().toString();
		Instant expiredAt = Instant.now().minus(ExportFileStore.TTL).minusSeconds(1);

		try (Consumer<String, String> consumer = resultsConsumer()) {
			embeddedKafka.consumeFromAnEmbeddedTopic(consumer, "ascii.export.results");
			sendSignedJob(expiredId, jobPayload(expiredId, "png", "sheet-ascii.png", expiredAt, JOB_TOKEN));
			sendSignedJob(liveId, jobPayload(liveId, "png", "sheet-ascii.png", Instant.now(), JOB_TOKEN));

			Map<String, Object> result = awaitResult(consumer, liveId);
			assertEquals("SUCCEEDED", result.get("status"));
			assertEquals(liveId, result.get("exportJobId"));

			mockMvc.perform(get("/internal/exports/" + liveId + "/file")
							.header(InternalTokenInterceptor.HEADER, ExportFileApiTest.TOKEN)
							.header(JobAccessTokens.HEADER, JOB_TOKEN))
					.andExpect(status().isOk());
			mockMvc.perform(get("/internal/exports/" + expiredId + "/file")
							.header(InternalTokenInterceptor.HEADER, ExportFileApiTest.TOKEN)
							.header(JobAccessTokens.HEADER, JOB_TOKEN))
					.andExpect(status().isNotFound());
			assertTrue(store.find(expiredId).isEmpty());
		} finally {
			store.put(new StoredExportFile(liveId, new byte[] {1}, "image/png", "sheet.png", expiredAt, JOB_TOKEN));
			store.find(liveId);
		}
	}

	@Test
	void unreadableJobJsonPublishesFailedResult() throws Exception {
		String jobId = UUID.randomUUID().toString();
		String payload = "{\"exportJobId\":\"" + jobId + "\",\"ascii\":\"@@\"";

		try (Consumer<String, String> consumer = resultsConsumer()) {
			embeddedKafka.consumeFromAnEmbeddedTopic(consumer, "ascii.export.results");
			sendSignedJob(jobId, payload);

			Map<String, Object> result = awaitResult(consumer, jobId);
			assertEquals("FAILED", result.get("status"));
			assertNotNull(result.get("problem"));
			@SuppressWarnings("unchecked")
			Map<String, Object> problem = (Map<String, Object>) result.get("problem");
			assertEquals("Invalid export job", problem.get("title"));
			assertEquals(400, ((Number) problem.get("status")).intValue());

			mockMvc.perform(get("/internal/exports/" + jobId + "/file")
							.header(InternalTokenInterceptor.HEADER, ExportFileApiTest.TOKEN)
							.header(JobAccessTokens.HEADER, JOB_TOKEN))
					.andExpect(status().isNotFound());
		}
	}

	@Test
	void invalidFormatPublishesFailedResult() throws Exception {
		String jobId = UUID.randomUUID().toString();
		String payload = """
				{"exportJobId":"%s","ascii":"%s","width":20,"height":1,"background":"dark","algorithm":"brightness","format":"heic","fileName":"sheet-ascii.heic","createdAt":"%s","accessToken":"%s"}
				""".formatted(jobId, asciiSheet(20, 1), Instant.now(), JOB_TOKEN);

		try (Consumer<String, String> consumer = resultsConsumer()) {
			embeddedKafka.consumeFromAnEmbeddedTopic(consumer, "ascii.export.results");
			sendSignedJob(jobId, payload);

			Map<String, Object> result = awaitResult(consumer, jobId);
			assertEquals("FAILED", result.get("status"));
			assertNotNull(result.get("problem"));
			@SuppressWarnings("unchecked")
			Map<String, Object> problem = (Map<String, Object>) result.get("problem");
			assertEquals("Invalid export job", problem.get("title"));
			assertEquals(400, ((Number) problem.get("status")).intValue());

			mockMvc.perform(get("/internal/exports/" + jobId + "/file")
							.header(InternalTokenInterceptor.HEADER, ExportFileApiTest.TOKEN)
							.header(JobAccessTokens.HEADER, JOB_TOKEN))
					.andExpect(status().isNotFound());
		}
	}

	@Test
	void unsignedKafkaJobIsIgnored() throws Exception {
		String jobId = UUID.randomUUID().toString();
		String payload = jobPayload(jobId, "png", "sheet-ascii.png", Instant.now(), JOB_TOKEN);

		kafkaTemplate.send("ascii.export.jobs", jobId, payload).get();
		Thread.sleep(1500);

		mockMvc.perform(get("/internal/exports/" + jobId + "/file")
						.header(InternalTokenInterceptor.HEADER, ExportFileApiTest.TOKEN)
						.header(JobAccessTokens.HEADER, JOB_TOKEN))
				.andExpect(status().isNotFound());
		assertTrue(store.find(jobId).isEmpty());
	}

	@Test
	void signedKafkaJobDoesNotOverwriteExistingExport() throws Exception {
		String jobId = UUID.randomUUID().toString();
		byte[] kept = new byte[] {9, 8, 7};
		store.put(new StoredExportFile(jobId, kept, "image/png", "kept.png", Instant.now(), JOB_TOKEN));
		String payload = jobPayload(jobId, "png", "sheet-ascii.png", Instant.now(), JOB_TOKEN);

		try {
			sendSignedJob(jobId, payload);
			Thread.sleep(1500);

			MvcResult file = mockMvc.perform(get("/internal/exports/" + jobId + "/file")
							.header(InternalTokenInterceptor.HEADER, ExportFileApiTest.TOKEN)
							.header(JobAccessTokens.HEADER, JOB_TOKEN))
					.andExpect(status().isOk())
					.andReturn();
			assertArrayEquals(kept, file.getResponse().getContentAsByteArray());
			assertEquals("kept.png", store.find(jobId).orElseThrow().fileName());
		} finally {
			Instant expired = Instant.now().minus(ExportFileStore.TTL).minusSeconds(1);
			store.put(new StoredExportFile(jobId, kept, "image/png", "kept.png", expired, JOB_TOKEN));
			store.find(jobId);
		}
	}

	private void sendSignedJob(String jobId, String payload) throws Exception {
		ProducerRecord<String, String> record = new ProducerRecord<>("ascii.export.jobs", jobId, payload);
		record.headers().add(ExportJobHmac.HEADER, hmacHex(payload).getBytes(StandardCharsets.UTF_8));
		kafkaTemplate.send(record).get();
	}

	private static String hmacHex(String payload) throws Exception {
		Mac mac = Mac.getInstance("HmacSHA256");
		mac.init(new SecretKeySpec(HMAC_SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
		return HexFormat.of().formatHex(mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
	}

	private Consumer<String, String> resultsConsumer() {
		Map<String, Object> props = KafkaTestUtils.consumerProps(
				embeddedKafka, "export-results-" + UUID.randomUUID(), true);
		props.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
		props.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
		return new DefaultKafkaConsumerFactory<String, String>(props).createConsumer();
	}

	private Map<String, Object> awaitResult(Consumer<String, String> consumer, String jobId) {
		Instant deadline = Instant.now().plus(Duration.ofSeconds(20));
		while (Instant.now().isBefore(deadline)) {
			ConsumerRecords<String, String> records = consumer.poll(Duration.ofMillis(500));
			for (ConsumerRecord<String, String> record : records) {
				if (jobId.equals(record.key()) || payloadHasJobId(record.value(), jobId)) {
					return JSON.parseMap(record.value());
				}
			}
		}
		throw new AssertionError("No export result for " + jobId);
	}

	private MvcResult awaitFile(String jobId, String accessToken) throws Exception {
		Instant deadline = Instant.now().plus(Duration.ofSeconds(20));
		MvcResult last = null;
		while (Instant.now().isBefore(deadline)) {
			last = mockMvc.perform(get("/internal/exports/" + jobId + "/file")
							.header(InternalTokenInterceptor.HEADER, ExportFileApiTest.TOKEN)
							.header(JobAccessTokens.HEADER, accessToken))
					.andReturn();
			if (last.getResponse().getStatus() == 200) {
				mockMvc.perform(get("/internal/exports/" + jobId + "/file")
								.header(InternalTokenInterceptor.HEADER, ExportFileApiTest.TOKEN)
								.header(JobAccessTokens.HEADER, accessToken))
						.andExpect(status().isOk())
						.andExpect(content().contentType("image/png"))
						.andExpect(header().string(
								HttpHeaders.CONTENT_DISPOSITION,
								"attachment; filename=\"sheet-ascii.png\""));
				return last;
			}
			Thread.sleep(50);
		}
		throw new AssertionError("Export file was not ready for " + jobId);
	}

	private static boolean payloadHasJobId(String payload, String jobId) {
		return payload != null && payload.contains("\"exportJobId\":\"" + jobId + "\"");
	}

	private static String jobPayload(String jobId, String format, String fileName, Instant createdAt, String accessToken) {
		return """
				{"exportJobId":"%s","ascii":"%s","width":20,"height":2,"background":"dark","algorithm":"brightness","format":"%s","fileName":"%s","createdAt":"%s","accessToken":"%s"}
				""".formatted(jobId, asciiSheet(20, 2), format, fileName, createdAt, accessToken);
	}

	private static String asciiSheet(int width, int height) {
		String line = "@".repeat(width);
		StringBuilder ascii = new StringBuilder();
		for (int row = 0; row < height; row++) {
			if (row > 0) {
				ascii.append("\\n");
			}
			ascii.append(line);
		}
		return ascii.toString();
	}

}
