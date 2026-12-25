package microarch.delivery.core.application.command;

import libs.ddd.DomainEventPublisher;
import libs.errs.GeneralErrors;
import microarch.delivery.core.domain.model.courier.AssignmentStatus;
import microarch.delivery.core.domain.model.courier.Courier;
import microarch.delivery.core.domain.model.kernel.Location;
import microarch.delivery.core.domain.model.kernel.Volume;
import microarch.delivery.core.domain.model.order.Order;
import microarch.delivery.core.domain.model.order.OrderStatus;
import microarch.delivery.core.domain.services.OrderDispatcher;
import microarch.delivery.core.ports.out.CourierRepository;
import microarch.delivery.core.ports.out.OrderRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

class AssignOrderCommandHandlerTest {

    private final OrderRepository orders = mock(OrderRepository.class);
    private final CourierRepository couriers = mock(CourierRepository.class);
    private final DomainEventPublisher events = mock(DomainEventPublisher.class);
    private final AssignOrderCommandHandler handler =
            new AssignOrderCommandHandlerImpl(orders, couriers, new OrderDispatcher(), events);

    @Test
    void testSuccessfulCase() {
        var order = createOrder(5);
        var far = Courier.create("Иван", Location.mustCreate(1, 1)).getValueOrThrow();
        var nearest = Courier.create("Анна", order.getLocation()).getValueOrThrow();
        when(orders.findAnyCreated()).thenReturn(Optional.of(order));
        when(couriers.findAll()).thenReturn(List.of(far, nearest));

        var result = handler.handle(new AssignOrderCommand());

        assertTrue(result.isSuccess());
        assertEquals(OrderStatus.ASSIGNED, order.getStatus());
        assertEquals(AssignmentStatus.ASSIGNED, nearest.getAssignments().get(order.getId()).status());
        verify(orders).update(same(order));
        verify(couriers).update(same(nearest));
        verify(couriers, never()).update(same(far));
        verify(events).publish(List.of(order));
    }

    @Test
    void testNoCreatedOrders() {
        when(orders.findAnyCreated()).thenReturn(Optional.empty());

        var result = handler.handle(new AssignOrderCommand());

        assertTrue(result.isSuccess());
        verify(orders).findAnyCreated();
        verifyNoMoreInteractions(orders);
        verifyNoInteractions(couriers, events);
    }

    @Test
    void testNullCommand() {
        var result = handler.handle(null);

        assertTrue(result.isFailure());
        assertEquals(GeneralErrors.valueIsRequired("command"), result.getError());
        verifyNoInteractions(orders, couriers, events);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("failureCases")
    void testFailureCases(String description, List<Courier> candidates) {
        var order = createOrder(5);
        when(orders.findAnyCreated()).thenReturn(Optional.of(order));
        when(couriers.findAll()).thenReturn(candidates);

        var result = handler.handle(new AssignOrderCommand());

        assertTrue(result.isFailure());
        assertEquals(OrderDispatcher.Errors.noSuitableCourier(), result.getError());
        verify(orders, never()).update(any());
        verify(couriers, never()).update(any());
        verifyNoInteractions(events);
    }

    private static Stream<Arguments> failureCases() {
        var courier = Courier.create("Иван", Location.mustCreate(1, 1)).getValueOrThrow();
        courier.assignOrder(createOrder(20)).getOrElseThrow();
        return Stream.of(
                Arguments.of(
                        "В системе нет курьеров",
                        List.of()
                ),
                Arguments.of(
                        "Единственный курьер полностью загружен",
                        List.of(courier)
                )
        );
    }

    private static Order createOrder(int volume) {
        return Order.create(UUID.randomUUID(), Location.mustCreate(3, 5), Volume.create(volume).getValueOrThrow())
                .getValueOrThrow();
    }
}
