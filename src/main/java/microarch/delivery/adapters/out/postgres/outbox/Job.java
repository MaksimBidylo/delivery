package microarch.delivery.adapters.out.postgres.outbox;

import com.fasterxml.jackson.databind.ObjectMapper;
import libs.ddd.DomainEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import microarch.delivery.core.ports.out.DomainEventProducer;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class Job {

    private final DomainEventProducer producer;
    private final OutboxJpaRepository jpa;
    private final ObjectMapper objectMapper;

    @Scheduled(fixedDelay = 1_000)
    public void run() {
        for (var message : jpa.findUnprocessedMessages()) {
            try {
                var type = Class.forName(message.getEventType(), false, DomainEvent.class.getClassLoader())
                        .asSubclass(DomainEvent.class);
                var event = objectMapper.readValue(message.getPayload(), type);
                producer.produce(event);
                message.markAsProcessed();
                jpa.save(message);
            } catch (Exception e) {
                log.error("Failed to publish outbox message {}", message.getId(), e);
            }
        }
    }
}
