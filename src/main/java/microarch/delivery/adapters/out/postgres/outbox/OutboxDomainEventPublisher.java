package microarch.delivery.adapters.out.postgres.outbox;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import libs.ddd.Aggregate;
import libs.ddd.DomainEventPublisher;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Repository
@RequiredArgsConstructor
public class OutboxDomainEventPublisher implements DomainEventPublisher {

    private final OutboxJpaRepository jpa;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void publish(Iterable<? extends Aggregate<?>> aggregates) {
        for (var aggregate : aggregates) {
            for (var event : aggregate.getDomainEvents()) {
                try {
                    var payload = objectMapper.writeValueAsString(event);
                    jpa.save(new OutboxMessage(event.getEventId(), event.getClass().getName(),
                            aggregate.getId().toString(), aggregate.getClass().getSimpleName(),
                            payload, event.getOccurredOnUtc()));
                } catch (JsonProcessingException e) {
                    throw new IllegalStateException("Failed to serialize outbox event " + event.getEventId(), e);
                }
            }
            aggregate.clearDomainEvents();
        }
    }
}
