package ivan.zelezinski.files;

import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

@Component
public class ExportJson {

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

	String writeResult(ExportJobResult result) {
		try {
			return jsonMapper.writeValueAsString(result);
		} catch (JacksonException ex) {
			throw new IllegalStateException("Export result could not be serialized", ex);
		}
	}

}
