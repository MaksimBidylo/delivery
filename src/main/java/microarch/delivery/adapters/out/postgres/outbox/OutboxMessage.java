package microarch.delivery.adapters.out.postgres.outbox;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import libs.errs.Error;
import libs.errs.Guard;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "outbox", indexes = @Index(columnList = "processed_on_utc, occurred_on_utc"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class OutboxMessage {

    @Id
    private UUID id;

    @Column(name = "event_type", nullable = false)
    private String eventType;

    @Column(name = "aggregate_id", nullable = false)
    private String aggregateId;

    @Column(name = "aggregate_type", nullable = false)
    private String aggregateType;

    @Column(nullable = false, columnDefinition = "text")
    private String payload;

    @Column(name = "occurred_on_utc", nullable = false)
    private Instant occurredOnUtc;

    @Column(name = "processed_on_utc")
    private Instant processedOnUtc;

    public OutboxMessage(UUID id, String eventType, String aggregateId, String aggregateType, String payload,
                         Instant occurredOnUtc) {
        Error.throwIf(Guard.combine(
                Guard.againstNullOrEmpty(id, "id"),
                Guard.againstNullOrEmpty(eventType, "eventType"),
                Guard.againstNullOrEmpty(aggregateId, "aggregateId"),
                Guard.againstNullOrEmpty(aggregateType, "aggregateType"),
                Guard.againstNullOrEmpty(payload, "payload")
        ));
        this.id = id;
        this.eventType = eventType;
        this.aggregateId = aggregateId;
        this.aggregateType = aggregateType;
        this.payload = payload;
        this.occurredOnUtc = Objects.requireNonNull(occurredOnUtc, "occurredOnUtc");
    }

    public void markAsProcessed() {
        processedOnUtc = Instant.now();
    }
}
