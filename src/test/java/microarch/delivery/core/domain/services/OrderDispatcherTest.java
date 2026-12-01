package microarch.delivery.core.domain.services;

import libs.errs.Error;
import libs.errs.GeneralErrors;
import microarch.delivery.core.domain.model.courier.Courier;
import microarch.delivery.core.domain.model.kernel.AssignmentStatus;
import microarch.delivery.core.domain.model.kernel.Location;
import microarch.delivery.core.domain.model.kernel.Volume;
import microarch.delivery.core.domain.model.order.Order;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.UUID;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OrderDispatcherTest {

    private final OrderDispatcher dispatcher = new OrderDispatcher();

    @ParameterizedTest
    @MethodSource("successfulCases")
    void dispatchesOrder(Order order, Courier courier, int expectedVolume) {
        var originalAssignmentCount = courier.getAssignments().size();

        var result = dispatcher.dispatch(order, courier);

        assertTrue(result.isSuccess());
        assertEquals(Volume.create(expectedVolume).getValueOrThrow(), courier.getVolume());
        var assignments = courier.getAssignments();
        assertEquals(originalAssignmentCount + 1, assignments.size());
        var assignment = assignments.get(order.getId());
        assertNotNull(assignment);
        assertEquals(order.getId(), assignment.orderId());
        assertEquals(order.getVolume(), assignment.volume());
        assertEquals(order.getLocation(), assignment.location());
        assertEquals(AssignmentStatus.ASSIGNED, assignment.status());
        assertEquals(Order.Errors.orderAlreadyAssigned(), order.assignOrder().getError());
    }

    private static Stream<Arguments> successfulCases() {
        var location = Location.mustCreate(5, 5);
        return Stream.of(
                Arguments.of(createOrder(1, location), courierWithVolume(0), 1),
                Arguments.of(createOrder(20, location), courierWithVolume(0), 20),
                Arguments.of(createOrder(15, location), courierWithVolume(5), 20)
        );
    }

    @ParameterizedTest
    @MethodSource("failureCases")
    void rejectsDispatchWithoutChangingState(
            Order order, Courier courier, Error expectedError, Error expectedOrderAssignmentError) {
        var originalVolume = courier == null ? null : courier.getVolume();
        var originalAssignments = courier == null ? null : courier.getAssignments();

        var result = dispatcher.dispatch(order, courier);

        assertTrue(result.isFailure());
        assertEquals(expectedError, result.getError());
        if (courier != null) {
            assertEquals(originalVolume, courier.getVolume());
            assertEquals(originalAssignments, courier.getAssignments());
        }
        if (order != null) {
            var orderResult = order.assignOrder();
            if (expectedOrderAssignmentError == null) {
                assertTrue(orderResult.isSuccess());
            } else {
                assertTrue(orderResult.isFailure());
                assertEquals(expectedOrderAssignmentError, orderResult.getError());
            }
        }
    }

    private static Stream<Arguments> failureCases() {
        var location = Location.mustCreate(5, 5);
        var tooMuchVolume = Courier.Errors.tooMuchVolume();
        var alreadyAssigned = Order.Errors.orderAlreadyAssigned();
        var alreadyCompleted = Order.Errors.orderAlreadyCompleted();

        var assignedCourier = courierWithVolume(0);
        var originalOrder = createOrder(5, location);
        assignedCourier.assignOrder(originalOrder).getOrElseThrow();
        var duplicateOrder = Order.create(originalOrder.getId(), location, Volume.create(1).getValueOrThrow())
                .getValueOrThrow();

        var completedCourier = courierWithVolume(0);
        var deliveredOrder = createOrder(5, location);
        completedCourier.assignOrder(deliveredOrder).getOrElseThrow();
        completedCourier.closeAssignment(deliveredOrder.getId()).getOrElseThrow();
        var completedDuplicate = Order.create(deliveredOrder.getId(), location, Volume.create(1).getValueOrThrow())
                .getValueOrThrow();

        var assignedOrder = createOrder(1, location);
        assignedOrder.assignOrder().getOrElseThrow();
        var completedOrder = createOrder(1, location);
        completedOrder.assignOrder().getOrElseThrow();
        completedOrder.completeOrder().getOrElseThrow();

        return Stream.of(
                Arguments.of(null, courierWithVolume(5), GeneralErrors.valueIsRequired("order"), null),
                Arguments.of(createOrder(1, location), null, GeneralErrors.valueIsRequired("courier"), null),
                Arguments.of(createOrder(21, location), courierWithVolume(0), tooMuchVolume, null),
                Arguments.of(createOrder(Integer.MAX_VALUE, location), courierWithVolume(1), tooMuchVolume, null),
                Arguments.of(duplicateOrder, assignedCourier, alreadyAssigned, null),
                Arguments.of(completedDuplicate, completedCourier, alreadyAssigned, null),
                Arguments.of(assignedOrder, courierWithVolume(5), alreadyAssigned, alreadyAssigned),
                Arguments.of(completedOrder, courierWithVolume(5), alreadyCompleted, alreadyCompleted)
        );
    }

    private static Courier courierWithVolume(int initialVolume) {
        var courier = Courier.create("Courier", Location.mustCreate(5, 5)).getValueOrThrow();
        if (initialVolume > 0) {
            courier.assignOrder(createOrder(initialVolume, courier.getLocation())).getOrElseThrow();
        }
        return courier;
    }

    private static Order createOrder(int volume, Location location) {
        return Order.create(UUID.randomUUID(), location, Volume.create(volume).getValueOrThrow()).getValueOrThrow();
    }
}
