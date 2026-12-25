package microarch.delivery.adapters.out.kafka;

import libs.ddd.DomainEvent;
import microarch.delivery.core.domain.model.kernel.Location;
import microarch.delivery.core.domain.model.kernel.Volume;
import microarch.delivery.core.domain.model.order.Order;
import microarch.delivery.core.ports.out.DomainEventProducer;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import queues.order.events.OrderEventsProto.OrderAssignedIntegrationEvent;
import queues.order.events.OrderEventsProto.OrderCompletedIntegrationEvent;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@SpringJUnitConfig(KafkaDomainEventProducer.class)
@TestPropertySource(properties = "app.kafka.order-events-topic=test.orders")
class KafkaDomainEventProducerTest {

    @Autowired
    private DomainEventProducer producer;

    @MockitoBean
    private KafkaTemplate<String, byte[]> kafka;

    private final ArgumentCaptor<ProducerRecord<String, byte[]>> records = ArgumentCaptor.captor();
    private final Order order = Order.create(UUID.randomUUID(), Location.mustCreate(2, 3),
            Volume.create(1).getValueOrThrow()).getValueOrThrow();

    @Test
    void sendsBothIntegrationEventsWithOrderKeyAndType() throws Exception {
        when(kafka.send(ArgumentMatchers.<ProducerRecord<String, byte[]>>any()))
                .thenReturn(CompletableFuture.completedFuture(null));
        order.assignOrder().getOrElseThrow();
        order.completeOrder().getOrElseThrow();
        order.getDomainEvents().forEach(producer::produce);

        verify(kafka, times(2)).send(records.capture());
        var assigned = records.getAllValues().getFirst();
        var completed = records.getAllValues().getLast();
        assertRecord(assigned, "OrderAssignedIntegrationEvent");
        assertRecord(completed, "OrderCompletedIntegrationEvent");
        assertEquals(order.getId().toString(), OrderAssignedIntegrationEvent.parseFrom(assigned.value()).getOrderId());
        assertEquals(order.getId().toString(), OrderCompletedIntegrationEvent.parseFrom(completed.value()).getOrderId());
    }

    @Test
    void rejectsUnknownEventBeforeSending() {
        var unknown = new DomainEvent(order.getId()) {};

        assertThrows(IllegalArgumentException.class, () -> producer.produce(unknown));
        verify(kafka, never()).send(records.capture());
    }

    @Test
    void reportsBrokerFailure() {
        var failure = new IllegalStateException("Broker unavailable");
        when(kafka.send(ArgumentMatchers.<ProducerRecord<String, byte[]>>any()))
                .thenReturn(CompletableFuture.failedFuture(failure));
        order.assignOrder().getOrElseThrow();
        var event = order.getDomainEvents().getFirst();

        var error = assertThrows(RuntimeException.class, () -> producer.produce(event));

        assertInstanceOf(ExecutionException.class, error.getCause());
        assertSame(failure, error.getCause().getCause());
    }

    @Test
    void restoresInterruptFlagWhenWaitingForKafka() {
        when(kafka.send(ArgumentMatchers.<ProducerRecord<String, byte[]>>any()))
                .thenReturn(new CompletableFuture<>());
        order.assignOrder().getOrElseThrow();
        var event = order.getDomainEvents().getFirst();

        Thread.currentThread().interrupt();
        try {
            var error = assertThrows(RuntimeException.class, () -> producer.produce(event));
            assertInstanceOf(InterruptedException.class, error.getCause());
            assertTrue(Thread.currentThread().isInterrupted());
        } finally {
            Thread.interrupted();
        }
    }

    private void assertRecord(ProducerRecord<String, byte[]> record, String type) {
        assertEquals("test.orders", record.topic());
        assertEquals(order.getId().toString(), record.key());
        assertEquals(type, new String(record.headers().lastHeader("eventType").value(), UTF_8));
    }
}
