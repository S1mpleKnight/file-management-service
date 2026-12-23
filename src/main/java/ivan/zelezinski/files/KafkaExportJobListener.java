package ivan.zelezinski.files;

import java.util.Optional;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.header.Header;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class KafkaExportJobListener {

	private final ExportJobProcessor processor;
	private final ExportJobHmac hmac;

	public KafkaExportJobListener(ExportJobProcessor processor, ExportJobHmac hmac) {
		this.processor = processor;
		this.hmac = hmac;
	}

	@KafkaListener(topics = "${ascii.export.jobs-topic}")
	public void onJob(ConsumerRecord<String, String> record) {
		Header header = record.headers().lastHeader(ExportJobHmac.HEADER);
		byte[] signature = Optional.ofNullable(header).map(Header::value).orElse(null);
		if (!hmac.matches(record.value(), signature)) {
			return;
		}
		processor.process(record.value());
	}

}
