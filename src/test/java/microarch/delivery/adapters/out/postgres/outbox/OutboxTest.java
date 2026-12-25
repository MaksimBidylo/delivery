package microarch.delivery.adapters.out.postgres.outbox;

import com.fasterxml.jackson.databind.ObjectMapper;
import libs.ddd.DomainEvent;
import libs.ddd.DomainEventPublisher;
import microarch.delivery.PostgresTestBase;
import microarch.delivery.adapters.out.postgres.CourierPostgresRepository;
import microarch.delivery.adapters.out.postgres.OrderPostgresRepository;
import microarch.delivery.core.application.command.AssignOrderCommand;
import microarch.delivery.core.application.command.AssignOrderCommandHandler;
import microarch.delivery.core.application.command.AssignOrderCommandHandlerImpl;
import microarch.delivery.core.application.command.CompleteOrderCommand;
import microarch.delivery.core.application.command.CompleteOrderCommandHandler;
import microarch.delivery.core.application.command.CompleteOrderCommandHandlerImpl;
import microarch.delivery.core.domain.model.courier.Courier;
import microarch.delivery.core.domain.model.kernel.Location;
import microarch.delivery.core.domain.model.kernel.Volume;
import microarch.delivery.core.domain.model.order.Order;
import microarch.delivery.core.domain.model.order.OrderStatus;
import microarch.delivery.core.domain.model.order.events.OrderAssignedDomainEvent;
import microarch.delivery.core.domain.model.order.events.OrderCompletedDomainEvent;
import microarch.delivery.core.domain.services.OrderDispatcher;
import microarch.delivery.core.ports.out.CourierRepository;
import microarch.delivery.core.ports.out.DomainEventProducer;
import microarch.delivery.core.ports.out.OrderRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.jackson.JacksonAutoConfiguration;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.transaction.TestTransaction;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.isA;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@DataJpaTest(showSql = false, properties = "spring.jpa.hibernate.ddl-auto=create-drop")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({JacksonAutoConfiguration.class, OutboxDomainEventPublisher.class, OrderPostgresRepository.class,
        CourierPostgresRepository.class, OrderDispatcher.class, AssignOrderCommandHandlerImpl.class,
        CompleteOrderCommandHandlerImpl.class})
class OutboxTest extends PostgresTestBase {

    @Autowired
    private OutboxJpaRepository outbox;
    @Autowired
    private DomainEventPublisher publisher;
    @Autowired
    private ObjectMapper mapper;
    @Autowired
    private OrderRepository orders;
    @Autowired
    private CourierRepository couriers;
    @Autowired
    private AssignOrderCommandHandler assign;
    @Autowired
    private CompleteOrderCommandHandler complete;

    private final DomainEventProducer producer = mock(DomainEventProducer.class);
    private final Order order = Order.create(UUID.randomUUID(), Location.mustCreate(2, 3),
            Volume.create(1).getValueOrThrow()).getValueOrThrow();
    private final Courier courier = Courier.create("Анна", order.getLocation()).getValueOrThrow();

    @Test
    void rollsBackOrderAndOutboxTogether() {
        saveOrderAndCourier();
        TestTransaction.start();
        assign.handle(new AssignOrderCommand()).getOrElseThrow();
        assertEquals(1, outbox.count());

        TestTransaction.flagForRollback();
        TestTransaction.end();

        assertEquals(0, outbox.count());
        assertEquals(OrderStatus.CREATED, orders.findById(order.getId()).orElseThrow().getStatus());
    }

    @Test
    void restoresEventFromCommittedJsonAndSkipsProcessedMessages() {
        order.assignOrder().getOrElseThrow();
        var original = order.getDomainEvents().getFirst();
        publisher.publish(List.of(order));
        assertTrue(order.getDomainEvents().isEmpty());
        TestTransaction.flagForCommit();
        TestTransaction.end();

        var message = outbox.findById(original.getEventId()).orElseThrow();
        assertEquals(OrderAssignedDomainEvent.class.getName(), message.getEventType());
        assertEquals("Order", message.getAggregateType());
        assertEquals(order.getId().toString(), message.getAggregateId());

        var job = new Job(producer, outbox, mapper);
        job.run();
        job.run();

        var sent = ArgumentCaptor.forClass(DomainEvent.class);
        verify(producer).produce(sent.capture());
        var event = assertInstanceOf(OrderAssignedDomainEvent.class, sent.getValue());
        assertEquals(original.getEventId(), event.getEventId());
        assertEquals(original.getOccurredOnUtc(), event.getOccurredOnUtc());
        assertEquals(order.getId(), event.getOrderId());
        assertNotNull(outbox.findById(message.getId()).orElseThrow().getProcessedOnUtc());
    }

    @Test
    void publishesRemainingMessagesAndRetriesOnlyTheFailedOne() {
        saveOrderAndCourier();
        assign.handle(new AssignOrderCommand()).getOrElseThrow();
        complete.handle(CompleteOrderCommand.create(courier.getId(), order.getId()).getValueOrThrow()).getOrElseThrow();
        assertEquals(2, outbox.findUnprocessedMessages().size());
        doThrow(new IllegalStateException("Broker unavailable")).doNothing()
                .when(producer).produce(isA(OrderAssignedDomainEvent.class));

        var job = new Job(producer, outbox, mapper);
        job.run();

        assertEquals(OrderStatus.COMPLETED, orders.findById(order.getId()).orElseThrow().getStatus());
        var pending = outbox.findUnprocessedMessages();
        assertEquals(1, pending.size());
        assertEquals(OrderAssignedDomainEvent.class.getName(), pending.getFirst().getEventType());

        job.run();

        verify(producer, times(2)).produce(isA(OrderAssignedDomainEvent.class));
        verify(producer).produce(isA(OrderCompletedDomainEvent.class));
        assertTrue(outbox.findUnprocessedMessages().isEmpty());
    }

    private void saveOrderAndCourier() {
        orders.add(order);
        couriers.add(courier);
        TestTransaction.flagForCommit();
        TestTransaction.end();
    }
}
