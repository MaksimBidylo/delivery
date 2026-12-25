package microarch.delivery.adapters.out.kafka;

import com.google.protobuf.Message;
import libs.ddd.DomainEvent;
import lombok.RequiredArgsConstructor;
import microarch.delivery.core.domain.model.order.events.OrderAssignedDomainEvent;
import microarch.delivery.core.domain.model.order.events.OrderCompletedDomainEvent;
import microarch.delivery.core.ports.out.DomainEventProducer;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import queues.order.events.OrderEventsProto.OrderAssignedIntegrationEvent;
import queues.order.events.OrderEventsProto.OrderCompletedIntegrationEvent;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.ExecutionException;

@Component
@RequiredArgsConstructor
public class KafkaDomainEventProducer implements DomainEventProducer {

    private final KafkaTemplate<String, byte[]> kafkaTemplate;

    @Value("${app.kafka.order-events-topic}")
    private String topic;

    @Override
    public void produce(DomainEvent event) {
        try {
            switch (event) {
                case OrderAssignedDomainEvent e -> send(e.getOrderId(), mapToProto(e));
                case OrderCompletedDomainEvent e -> send(e.getOrderId(), mapToProto(e));
                default -> throw new IllegalArgumentException("Unknown event type: " + event.getClass().getName());
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException("Kafka publish interrupted", e);
        } catch (ExecutionException e) {
            throw new RuntimeException("Kafka publish failed", e);
        }
    }

    private void send(UUID orderId, Message event) throws InterruptedException, ExecutionException {
        var record = new ProducerRecord<>(topic, orderId.toString(), event.toByteArray());
        var type = event.getDescriptorForType().getName();
        record.headers().add("eventType", type.getBytes(StandardCharsets.UTF_8));
        kafkaTemplate.send(record).get();
    }

    private OrderAssignedIntegrationEvent mapToProto(OrderAssignedDomainEvent event) {
        return OrderAssignedIntegrationEvent.newBuilder().setOrderId(event.getOrderId().toString()).build();
    }

    private OrderCompletedIntegrationEvent mapToProto(OrderCompletedDomainEvent event) {
        return OrderCompletedIntegrationEvent.newBuilder().setOrderId(event.getOrderId().toString()).build();
    }
}
