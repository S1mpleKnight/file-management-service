package ivan.zelezinski.files;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Component
public class ExportJson {

	private static final Pattern EXPORT_JOB_ID =
			Pattern.compile("\"exportJobId\"\\s*:\\s*\"([^\"\\\\]*(?:\\\\.[^\"\\\\]*)*)\"");

	private final JsonMapper jsonMapper;

	public ExportJson(JsonMapper jsonMapper) {
		this.jsonMapper = jsonMapper;
	}

	ExportJob readJob(String payload) {
		try {
			return jsonMapper.readValue(payload, ExportJob.class);
		} catch (JacksonException ex) {
			throw new InvalidExportJobException("invalid-export-job");
		}
	}

	Optional<String> readExportJobId(String payload) {
		if (payload == null || payload.isBlank()) {
			return Optional.empty();
		}
		try {
			return exportJobIdFromTree(jsonMapper.readTree(payload));
		} catch (JacksonException ex) {
			return exportJobIdFromText(payload);
		}
	}

	private static Optional<String> exportJobIdFromTree(JsonNode root) {
		return Optional.ofNullable(root)
				.map(node -> node.get("exportJobId"))
				.filter(JsonNode::isString)
				.map(JsonNode::stringValue)
				.filter(id -> id != null && !id.isBlank());
	}

	private static Optional<String> exportJobIdFromText(String payload) {
		Matcher matcher = EXPORT_JOB_ID.matcher(payload);
		if (!matcher.find()) {
			return Optional.empty();
		}
		String exportJobId = matcher.group(1);
		if (exportJobId == null || exportJobId.isBlank()) {
			return Optional.empty();
		}
		return Optional.of(exportJobId);
	}

	String writeResult(ExportJobResult result) {
		try {
			return jsonMapper.writeValueAsString(result);
		} catch (JacksonException ex) {
			throw new IllegalStateException("Export result could not be serialized", ex);
		}
	}

}
