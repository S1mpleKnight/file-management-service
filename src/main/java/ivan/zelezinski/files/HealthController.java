package ivan.zelezinski.files;

import java.util.Collection;
import org.apache.kafka.common.TopicPartition;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.kafka.config.KafkaListenerEndpointRegistry;
import org.springframework.kafka.listener.MessageListenerContainer;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HealthController {

	private final KafkaListenerEndpointRegistry registry;

	public HealthController(KafkaListenerEndpointRegistry registry) {
		this.registry = registry;
	}

	@GetMapping("/health")
	public ResponseEntity<Void> health() {
		if (exportListenerReady()) {
			return ResponseEntity.ok().build();
		}
		return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).build();
	}

	private boolean exportListenerReady() {
		Collection<MessageListenerContainer> containers = registry.getListenerContainers();
		if (containers.isEmpty()) {
			return false;
		}
		for (MessageListenerContainer container : containers) {
			if (!container.isRunning()) {
				return false;
			}
			Collection<TopicPartition> assigned = container.getAssignedPartitions();
			if (assigned == null || assigned.isEmpty()) {
				return false;
			}
		}
		return true;
	}

}
