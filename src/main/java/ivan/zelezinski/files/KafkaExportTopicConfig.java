package ivan.zelezinski.files;

import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.config.TopicConfig;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
@ConditionalOnProperty(name = "spring.kafka.listener.auto-startup", havingValue = "true", matchIfMissing = true)
public class KafkaExportTopicConfig {

	@Bean
	NewTopic exportJobsTopic(@Value("${ascii.export.jobs-topic}") String topic) {
		return shortLivedTopic(topic);
	}

	@Bean
	NewTopic exportResultsTopic(@Value("${ascii.export.results-topic}") String topic) {
		return shortLivedTopic(topic);
	}

	private static NewTopic shortLivedTopic(String topic) {
		return TopicBuilder.name(topic)
				.partitions(1)
				.replicas(1)
				.config(TopicConfig.RETENTION_MS_CONFIG, "1800000")
				.config(TopicConfig.SEGMENT_MS_CONFIG, "300000")
				.build();
	}

}
