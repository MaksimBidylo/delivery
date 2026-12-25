package microarch.delivery.adapters.out.kafka;

import libs.ddd.DomainEvent;
import libs.ddd.DomainEventPublisher;
import microarch.delivery.PostgresTestBase;
import microarch.delivery.SimpleDomainEventPublisher;
import microarch.delivery.adapters.out.postgres.CourierPostgresRepository;
import microarch.delivery.adapters.out.postgres.OrderPostgresRepository;
import microarch.delivery.core.application.command.AssignOrderCommand;
import microarch.delivery.core.application.command.AssignOrderCommandHandler;
import microarch.delivery.core.application.command.AssignOrderCommandHandlerImpl;
import microarch.delivery.core.application.command.CompleteOrderCommand;
import microarch.delivery.core.application.command.CompleteOrderCommandHandler;
import microarch.delivery.core.application.command.CompleteOrderCommandHandlerImpl;
import microarch.delivery.core.domain.model.courier.AssignmentStatus;
import microarch.delivery.core.domain.model.courier.Courier;
import microarch.delivery.core.domain.model.kernel.Location;
import microarch.delivery.core.domain.model.kernel.Volume;
import microarch.delivery.core.domain.model.order.Order;
import microarch.delivery.core.domain.model.order.OrderStatus;
import microarch.delivery.core.domain.services.OrderDispatcher;
import microarch.delivery.core.ports.out.CourierRepository;
import microarch.delivery.core.ports.out.DomainEventProducer;
import microarch.delivery.core.ports.out.OrderRepository;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.transaction.TestTransaction;
import queues.order.events.OrderEventsProto.OrderAssignedIntegrationEvent;
import queues.order.events.OrderEventsProto.OrderCompletedIntegrationEvent;

import java.util.List;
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

@DataJpaTest(showSql = false, properties = {
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.kafka.order-events-topic=test.orders"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({SimpleDomainEventPublisher.class, KafkaDomainEventProducer.class,
        OrderPostgresRepository.class, CourierPostgresRepository.class, OrderDispatcher.class,
        AssignOrderCommandHandlerImpl.class, CompleteOrderCommandHandlerImpl.class})
class KafkaDomainEventProducerTest extends PostgresTestBase {

    @Autowired
    private DomainEventPublisher events;

    @Autowired
    private DomainEventProducer producer;

    @Autowired
    private OrderRepository orders;

    @Autowired
    private CourierRepository couriers;

    @Autowired
    private AssignOrderCommandHandler assignOrder;

    @Autowired
    private CompleteOrderCommandHandler completeOrder;

    @MockitoBean
    private KafkaTemplate<String, byte[]> kafka;

    private final ArgumentCaptor<ProducerRecord<String, byte[]>> records = ArgumentCaptor.captor();
    private final Order order = Order.create(UUID.randomUUID(), Location.mustCreate(2, 3),
            Volume.create(1).getValueOrThrow()).getValueOrThrow();
    private final Courier courier = Courier.create("Анна", order.getLocation()).getValueOrThrow();

    @Test
    void sendsEachEventOnceBeforeCommit() throws Exception {
        when(kafka.send(ArgumentMatchers.<ProducerRecord<String, byte[]>>any()))
                .thenReturn(CompletableFuture.completedFuture(null));
        order.assignOrder().getOrElseThrow();
        events.publish(List.of(order));
        assertTrue(order.getDomainEvents().isEmpty());
        order.completeOrder().getOrElseThrow();
        events.publish(List.of(order));
        assertTrue(order.getDomainEvents().isEmpty());

        verify(kafka, times(2)).send(records.capture());
        var assigned = records.getAllValues().getFirst();
        var completed = records.getAllValues().getLast();
        assertRecord(assigned, "OrderAssignedIntegrationEvent");
        assertRecord(completed, "OrderCompletedIntegrationEvent");
        assertEquals(order.getId().toString(), OrderAssignedIntegrationEvent.parseFrom(assigned.value()).getOrderId());
        assertEquals(order.getId().toString(), OrderCompletedIntegrationEvent.parseFrom(completed.value()).getOrderId());
    }

    @Test
    void rollsBackAssignmentOnKafkaFailure() {
        saveOrderAndCourierAndFailKafka();

        var error = assertThrows(RuntimeException.class, () -> assignOrder.handle(new AssignOrderCommand()));

        assertInstanceOf(ExecutionException.class, error.getCause());
        TestTransaction.start();
        assertEquals(OrderStatus.CREATED, orders.findById(order.getId()).orElseThrow().getStatus());
        assertTrue(couriers.findById(courier.getId()).orElseThrow().getAssignments().isEmpty());
    }

    @Test
    void rollsBackCompletionOnKafkaFailure() {
        order.assignOrder().getOrElseThrow();
        courier.assignOrder(order).getOrElseThrow();
        saveOrderAndCourierAndFailKafka();
        var command = CompleteOrderCommand.create(courier.getId(), order.getId()).getValueOrThrow();

        var error = assertThrows(RuntimeException.class, () -> completeOrder.handle(command));

        assertInstanceOf(ExecutionException.class, error.getCause());
        TestTransaction.start();
        assertEquals(OrderStatus.ASSIGNED, orders.findById(order.getId()).orElseThrow().getStatus());
        var savedCourier = couriers.findById(courier.getId()).orElseThrow();
        assertEquals(AssignmentStatus.ASSIGNED, savedCourier.getAssignments().get(order.getId()).status());
    }

    private void saveOrderAndCourierAndFailKafka() {
        orders.add(order);
        couriers.add(courier);
        TestTransaction.flagForCommit();
        TestTransaction.end();
        when(kafka.send(ArgumentMatchers.<ProducerRecord<String, byte[]>>any()))
                .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("Broker unavailable")));
    }

    @Test
    void rejectsUnknownEventBeforeSending() {
        var unknown = new DomainEvent(order.getId()) {};

        assertThrows(IllegalArgumentException.class, () -> producer.produce(unknown));
        verify(kafka, never()).send(records.capture());
    }

    @Test
    void retainsEventsOnBrokerFailure() {
        var failure = new IllegalStateException("Broker unavailable");
        when(kafka.send(ArgumentMatchers.<ProducerRecord<String, byte[]>>any()))
                .thenReturn(CompletableFuture.failedFuture(failure));
        order.assignOrder().getOrElseThrow();
        var event = order.getDomainEvents().getFirst();

        var error = assertThrows(RuntimeException.class, () -> events.publish(List.of(order)));

        assertInstanceOf(ExecutionException.class, error.getCause());
        assertSame(failure, error.getCause().getCause());
        assertEquals(List.of(event), order.getDomainEvents());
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
