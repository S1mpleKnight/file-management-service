package ivan.zelezinski.files;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class KafkaExportJobListener {

	private final ExportJobProcessor processor;

	public KafkaExportJobListener(ExportJobProcessor processor) {
		this.processor = processor;
	}

	@KafkaListener(topics = "${ascii.export.jobs-topic}")
	public void onJob(String payload) {
		processor.process(payload);
	}

}
