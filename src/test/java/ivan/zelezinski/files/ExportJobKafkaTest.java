package ivan.zelezinski.files;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.ConsumerRecords;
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

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private KafkaTemplate<String, String> kafkaTemplate;

	@Autowired
	private EmbeddedKafkaBroker embeddedKafka;

	@Autowired
	private ExportFileStore store;

	@Test
	void kafkaJobRasterizesAsciiSheetAndServesFile() throws Exception {
		String jobId = UUID.randomUUID().toString();
		String payload = """
				{"exportJobId":"%s","ascii":"@@\\n@@","width":2,"height":2,"background":"dark","algorithm":"brightness","format":"png","fileName":"sheet-ascii.png","createdAt":"%s"}
				""".formatted(jobId, Instant.now());

		try (Consumer<String, String> consumer = resultsConsumer()) {
			embeddedKafka.consumeFromAnEmbeddedTopic(consumer, "ascii.export.results");
			kafkaTemplate.send("ascii.export.jobs", jobId, payload).get();

			Map<String, Object> result = awaitResult(consumer, jobId);
			assertEquals("SUCCEEDED", result.get("status"));
			assertEquals("image/png", result.get("contentType"));
			assertEquals("sheet-ascii.png", result.get("fileName"));

			MvcResult file = awaitFile(jobId);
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
		store.put(new StoredExportFile(keptId, new byte[] {1, 2, 3}, "image/png", "kept.png", Instant.now()));
		for (int i = 1; i < ExportFileStore.MAX_FILES; i++) {
			String id = UUID.randomUUID().toString();
			storedIds.add(id);
			store.put(new StoredExportFile(id, new byte[] {1}, "image/png", "sheet.png", Instant.now()));
		}

		String jobId = UUID.randomUUID().toString();
		String payload = """
				{"exportJobId":"%s","ascii":"@@\\n@@","width":2,"height":2,"background":"dark","algorithm":"brightness","format":"png","fileName":"sheet-ascii.png"}
				""".formatted(jobId);

		try (Consumer<String, String> consumer = resultsConsumer()) {
			embeddedKafka.consumeFromAnEmbeddedTopic(consumer, "ascii.export.results");
			kafkaTemplate.send("ascii.export.jobs", jobId, payload).get();

			Map<String, Object> result = awaitResult(consumer, jobId);
			assertEquals("FAILED", result.get("status"));
			assertNotNull(result.get("problem"));
			@SuppressWarnings("unchecked")
			Map<String, Object> problem = (Map<String, Object>) result.get("problem");
			assertEquals("Store full", problem.get("title"));
			assertEquals(409, ((Number) problem.get("status")).intValue());

			mockMvc.perform(get("/internal/exports/" + keptId + "/file"))
					.andExpect(status().isOk());
			mockMvc.perform(get("/internal/exports/" + jobId + "/file"))
					.andExpect(status().isNotFound());
		} finally {
			Instant expired = Instant.now().minus(ExportFileStore.TTL).minusSeconds(1);
			for (String id : storedIds) {
				store.put(new StoredExportFile(id, new byte[] {1}, "image/png", "sheet.png", expired));
			}
			store.find(keptId);
		}
	}

	@Test
	void jobCreatedAtPastTtlIsNotServed() throws Exception {
		String jobId = UUID.randomUUID().toString();
		Instant createdAt = Instant.now().minus(ExportFileStore.TTL).minusSeconds(1);
		String payload = """
				{"exportJobId":"%s","ascii":"@@\\n@@","width":2,"height":2,"background":"dark","algorithm":"brightness","format":"png","fileName":"sheet-ascii.png","createdAt":"%s"}
				""".formatted(jobId, createdAt);

		try (Consumer<String, String> consumer = resultsConsumer()) {
			embeddedKafka.consumeFromAnEmbeddedTopic(consumer, "ascii.export.results");
			kafkaTemplate.send("ascii.export.jobs", jobId, payload).get();

			Map<String, Object> result = awaitResult(consumer, jobId);
			assertEquals("SUCCEEDED", result.get("status"));
			mockMvc.perform(get("/internal/exports/" + jobId + "/file"))
					.andExpect(status().isNotFound());
		} finally {
			store.remove(jobId);
		}
	}

	@Test
	void invalidFormatPublishesFailedResult() throws Exception {
		String jobId = UUID.randomUUID().toString();
		String payload = """
				{"exportJobId":"%s","ascii":"@@","width":2,"height":1,"background":"dark","algorithm":"brightness","format":"heic","fileName":"sheet-ascii.heic"}
				""".formatted(jobId);

		try (Consumer<String, String> consumer = resultsConsumer()) {
			embeddedKafka.consumeFromAnEmbeddedTopic(consumer, "ascii.export.results");
			kafkaTemplate.send("ascii.export.jobs", jobId, payload).get();

			Map<String, Object> result = awaitResult(consumer, jobId);
			assertEquals("FAILED", result.get("status"));
			assertNotNull(result.get("problem"));
			@SuppressWarnings("unchecked")
			Map<String, Object> problem = (Map<String, Object>) result.get("problem");
			assertEquals("Invalid export job", problem.get("title"));
			assertEquals(400, ((Number) problem.get("status")).intValue());

			mockMvc.perform(get("/internal/exports/" + jobId + "/file"))
					.andExpect(status().isNotFound());
		}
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

	private MvcResult awaitFile(String jobId) throws Exception {
		Instant deadline = Instant.now().plus(Duration.ofSeconds(20));
		MvcResult last = null;
		while (Instant.now().isBefore(deadline)) {
			last = mockMvc.perform(get("/internal/exports/" + jobId + "/file"))
					.andReturn();
			if (last.getResponse().getStatus() == 200) {
				mockMvc.perform(get("/internal/exports/" + jobId + "/file"))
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

}
