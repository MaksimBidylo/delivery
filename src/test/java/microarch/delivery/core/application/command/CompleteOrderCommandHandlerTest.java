package microarch.delivery.core.application.command;

import libs.ddd.DomainEventPublisher;
import libs.errs.Error;
import libs.errs.GeneralErrors;
import microarch.delivery.core.domain.model.courier.AssignmentStatus;
import microarch.delivery.core.domain.model.courier.Courier;
import microarch.delivery.core.domain.model.kernel.Location;
import microarch.delivery.core.domain.model.kernel.Volume;
import microarch.delivery.core.domain.model.order.Order;
import microarch.delivery.core.domain.model.order.OrderStatus;
import microarch.delivery.core.ports.out.CourierRepository;
import microarch.delivery.core.ports.out.OrderRepository;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class CompleteOrderCommandHandlerTest {

    private final CourierRepository couriers = mock(CourierRepository.class);
    private final OrderRepository orders = mock(OrderRepository.class);
    private final DomainEventPublisher events = mock(DomainEventPublisher.class);
    private final CompleteOrderCommandHandler handler = new CompleteOrderCommandHandlerImpl(couriers, orders, events);

    private final Courier courier = Courier.create("Анна", Location.mustCreate(3, 4)).getValueOrThrow();
    private final Order order = Order.create(UUID.randomUUID(), Location.mustCreate(3, 5),
            Volume.create(5).getValueOrThrow()).getValueOrThrow();
    private final CompleteOrderCommand command = CompleteOrderCommand.create(courier.getId(), order.getId())
            .getValueOrThrow();

    @Test
    void testSuccessfulCase() {
        givenAssignedOrder();

        var result = handler.handle(command);

        assertTrue(result.isSuccess());
        verify(couriers).update(same(courier));
        verify(orders).update(same(order));
        verify(events).publish(List.of(order));
        assertEquals(AssignmentStatus.COMPLETED, courier.getAssignments().get(order.getId()).status());
        assertEquals(Volume.ZERO_VOLUME, courier.getVolume());
        assertEquals(OrderStatus.COMPLETED, order.getStatus());
    }

    @Test
    void testNullCommand() {
        var result = handler.handle(null);

        assertTrue(result.isFailure());
        assertEquals(GeneralErrors.valueIsRequired("command"), result.getError());
        verifyNoInteractions(couriers, orders, events);
    }

    @Test
    void testCourierNotFound() {
        when(couriers.findById(courier.getId())).thenReturn(Optional.empty());

        assertFailure(GeneralErrors.notFound("courier", courier.getId()));
        verifyNoInteractions(orders);
    }

    @Test
    void testOrderNotFound() {
        when(couriers.findById(courier.getId())).thenReturn(Optional.of(courier));
        when(orders.findById(order.getId())).thenReturn(Optional.empty());

        assertFailure(GeneralErrors.notFound("order", order.getId()));
    }

    @Test
    void testWrongCourier() {
        givenCourierAndOrder();
        order.assignOrder().getOrElseThrow();

        assertFailure(GeneralErrors.notFound("assignment", order.getId()));
        assertEquals(OrderStatus.ASSIGNED, order.getStatus());
    }

    @Test
    void testTooFar() {
        givenAssignedOrder();
        courier.move(Location.mustCreate(3, 3)).getOrElseThrow();

        assertFailure(Courier.Errors.distanceFarFromAssignmentLocation());
        assertEquals(OrderStatus.ASSIGNED, order.getStatus());
    }

    @Test
    void testAlreadyCompleted() {
        givenAssignedOrder();
        courier.closeAssignment(order.getId()).getOrElseThrow();
        order.completeOrder().getOrElseThrow();

        assertFailure(Courier.Errors.assignmentAlreadyCompleted());
    }

    @Test
    void testInvalidOrderStatus() {
        givenCourierAndOrder();
        courier.assignOrder(order).getOrElseThrow();

        assertFailure(Order.Errors.orderShouldBeAssigned());
    }

    private void givenCourierAndOrder() {
        when(couriers.findById(courier.getId())).thenReturn(Optional.of(courier));
        when(orders.findById(order.getId())).thenReturn(Optional.of(order));
    }

    private void givenAssignedOrder() {
        givenCourierAndOrder();
        order.assignOrder().getOrElseThrow();
        order.clearDomainEvents();
        courier.assignOrder(order).getOrElseThrow();
    }

    private void assertFailure(Error expectedError) {
        var result = handler.handle(command);

        assertTrue(result.isFailure());
        assertEquals(expectedError, result.getError());
        verify(couriers, never()).update(any());
        verify(orders, never()).update(any());
        verifyNoInteractions(events);
    }
}
