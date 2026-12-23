package ivan.zelezinski.files;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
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
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.kafka.test.utils.KafkaTestUtils;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = {
		"spring.kafka.listener.auto-startup=true",
		"spring.kafka.consumer.group-id=file-management-export-sheet-caps-test"
})
@AutoConfigureMockMvc
@EmbeddedKafka(topics = { "ascii.export.jobs", "ascii.export.results" }, partitions = 1)
class ExportSheetCapsKafkaTest {

	private static final JsonParser JSON = JsonParserFactory.getJsonParser();
	private static final String HMAC_SECRET = "test-export-hmac-secret-32bytes!!";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private KafkaTemplate<String, String> kafkaTemplate;

	@Autowired
	private EmbeddedKafkaBroker embeddedKafka;

	@Test
	void widthBelowMinimumPublishesFailedResult() throws Exception {
		assertRejected(sheetJob(19, 1, asciiSheet(19, 1)));
	}

	@Test
	void widthAboveMaximumPublishesFailedResult() throws Exception {
		assertRejected(sheetJob(401, 1, asciiSheet(401, 1)));
	}

	@Test
	void heightAboveMaximumPublishesFailedResult() throws Exception {
		assertRejected(sheetJob(20, 401, asciiSheet(20, 401)));
	}

	@Test
	void asciiShorterThanGridPublishesFailedResult() throws Exception {
		assertRejected(sheetJob(20, 2, asciiSheet(20, 1)));
	}

	@Test
	void asciiLongerThanGridPublishesFailedResult() throws Exception {
		assertRejected(sheetJob(20, 1, asciiSheet(20, 1) + "@"));
	}

	@Test
	void asciiLineWiderThanGridPublishesFailedResult() throws Exception {
		assertRejected(sheetJob(20, 1, asciiSheet(21, 1)));
	}

	private void assertRejected(String payload) throws Exception {
		String jobId = jobId(payload);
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
							.header(JobAccessTokens.HEADER, "job-token"))
					.andExpect(status().isNotFound());
		}
	}

	private static String sheetJob(int width, int height, String ascii) {
		String jobId = UUID.randomUUID().toString();
		return """
				{"exportJobId":"%s","ascii":"%s","width":%d,"height":%d,"background":"dark","algorithm":"brightness","format":"png","fileName":"sheet-ascii.png","createdAt":"%s","accessToken":"job-token"}
				""".formatted(jobId, ascii.replace("\n", "\\n"), width, height, Instant.now());
	}

	private static String asciiSheet(int width, int height) {
		String line = "@".repeat(width);
		StringBuilder ascii = new StringBuilder();
		for (int row = 0; row < height; row++) {
			if (row > 0) {
				ascii.append('\n');
			}
			ascii.append(line);
		}
		return ascii.toString();
	}

	private static String jobId(String payload) {
		int start = payload.indexOf("\"exportJobId\":\"") + "\"exportJobId\":\"".length();
		int end = payload.indexOf('"', start);
		return payload.substring(start, end);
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

	private static boolean payloadHasJobId(String payload, String jobId) {
		return payload != null && payload.contains("\"exportJobId\":\"" + jobId + "\"");
	}

}
