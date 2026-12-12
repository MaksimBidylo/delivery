package microarch.delivery.core.domain.services;

import libs.errs.Error;
import libs.errs.GeneralErrors;
import microarch.delivery.core.domain.model.courier.Assignment.AssignmentSnapshot;
import microarch.delivery.core.domain.model.courier.AssignmentStatus;
import microarch.delivery.core.domain.model.courier.Courier;
import microarch.delivery.core.domain.model.kernel.Location;
import microarch.delivery.core.domain.model.kernel.Volume;
import microarch.delivery.core.domain.model.order.Order;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OrderDispatcherTest {

    private final OrderDispatcher dispatcher = new OrderDispatcher();

    @ParameterizedTest(name = "{0}")
    @MethodSource("successfulCases")
    void testSuccessfulCases(
            String description,
            Order order,
            List<Courier> couriers,
            Courier expectedWinner,
            int expectedVolume
    ) {
        var originalVolumes = couriers.stream().map(Courier::getVolume).toList();
        var originalAssignments = couriers.stream().map(Courier::getAssignments).toList();
        var originalLocations = couriers.stream().map(Courier::getLocation).toList();

        var result = dispatcher.dispatch(order, couriers);

        assertTrue(result.isSuccess());
        assertSame(expectedWinner, result.getValue());
        assertAssignment(order, expectedWinner, expectedVolume);
        assertCouriersState(couriers, expectedWinner, originalVolumes, originalAssignments, originalLocations);
    }

    private static Stream<Arguments> successfulCases() {
        var location = Location.mustCreate(5, 5);
        var onlyCourier = courierAt(1, 1, 0);
        var maximumOrderCourier = courierAt(5, 4, 0);
        var nearest = courierAt(5, 4, 0);
        var afterFullCourier = courierAt(1, 1, 0);
        var afterPartiallyLoadedCourier = courierAt(3, 5, 0);
        var exactFit = courierAt(5, 4, 5);
        var atDestination = courierAt(5, 5, 0);
        var firstAtEqualDistance = courierAt(5, 4, 15);
        var movedCourier = courierAt(5, 2, 5);
        movedCourier.move(Location.mustCreate(5, 3)).getOrElseThrow();
        movedCourier.move(Location.mustCreate(5, 4)).getOrElseThrow();
        movedCourier.move(location).getOrElseThrow();
        var nearestByManhattanDistance = courierAt(8, 5, 0);

        return Stream.of(
                Arguments.of(
                        "Единственный подходящий курьер получает заказ",
                        createOrder(1, location),
                        List.of(onlyCourier),
                        onlyCourier,
                        1
                ),
                Arguments.of(
                        "Заказ на 20 литров получает только пустой курьер",
                        createOrder(20, location),
                        List.of(courierAt(5, 5, 1), maximumOrderCourier),
                        maximumOrderCourier,
                        20
                ),
                Arguments.of(
                        "Выбирается ближайший курьер, даже если он последний в списке",
                        createOrder(1, location),
                        List.of(courierAt(1, 1, 0), courierAt(3, 5, 0), nearest),
                        nearest,
                        1
                ),
                Arguments.of(
                        "Полностью загруженный ближайший курьер пропускается",
                        createOrder(1, location),
                        List.of(courierAt(5, 5, 20), afterFullCourier),
                        afterFullCourier,
                        1
                ),
                Arguments.of(
                        "Ближайший курьер с недостаточным свободным объёмом пропускается",
                        createOrder(6, location),
                        List.of(courierAt(5, 4, 15), afterPartiallyLoadedCourier),
                        afterPartiallyLoadedCourier,
                        6
                ),
                Arguments.of(
                        "Заказ можно назначить ровно до лимита в 20 литров",
                        createOrder(15, location),
                        List.of(courierAt(1, 1, 0), exactFit),
                        exactFit,
                        20
                ),
                Arguments.of(
                        "Курьер в клетке заказа имеет нулевое расстояние",
                        createOrder(1, location),
                        List.of(courierAt(5, 4, 0), atDestination),
                        atDestination,
                        1
                ),
                Arguments.of(
                        "При равном расстоянии выбирается первый курьер в списке",
                        createOrder(5, location),
                        List.of(firstAtEqualDistance, courierAt(4, 5, 0)),
                        firstAtEqualDistance,
                        20
                ),
                Arguments.of(
                        "Для выбора используется текущее положение курьера после движения",
                        createOrder(1, location),
                        List.of(courierAt(5, 4, 0), movedCourier),
                        movedCourier,
                        6
                ),
                Arguments.of(
                        "Ближайший курьер определяется по манхэттенскому расстоянию",
                        createOrder(1, location),
                        List.of(courierAt(7, 7, 0), nearestByManhattanDistance),
                        nearestByManhattanDistance,
                        1
                )
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("failureCases")
    void testFailureCases(
            String description,
            Order order,
            List<Courier> couriers,
            Error expectedError,
            Error expectedOrderAssignmentError
    ) {
        var presentCouriers = couriers == null
                ? List.<Courier>of()
                : couriers.stream().filter(Objects::nonNull).toList();
        var originalVolumes = presentCouriers.stream().map(Courier::getVolume).toList();
        var originalAssignments = presentCouriers.stream().map(Courier::getAssignments).toList();
        var originalLocations = presentCouriers.stream().map(Courier::getLocation).toList();

        var result = dispatcher.dispatch(order, couriers);

        assertTrue(result.isFailure());
        assertEquals(expectedError, result.getError());
        assertCouriersState(presentCouriers, null, originalVolumes, originalAssignments, originalLocations);
        assertOrderState(order, expectedOrderAssignmentError);
    }

    private static Stream<Arguments> failureCases() {
        var location = Location.mustCreate(5, 5);
        var noSuitableCourier = OrderDispatcher.Errors.noSuitableCourier();
        var alreadyAssigned = Order.Errors.orderAlreadyAssigned();
        var alreadyCompleted = Order.Errors.orderAlreadyCompleted();

        var assignedCourier = courierAt(5, 4, 0);
        var originalOrder = createOrder(5, location);
        assignedCourier.assignOrder(originalOrder).getOrElseThrow();
        originalOrder.assignOrder().getOrElseThrow();
        var duplicateOrder = Order.create(originalOrder.getId(), location, Volume.create(1).getValueOrThrow())
                .getValueOrThrow();

        var completedCourier = courierAt(5, 4, 0);
        var deliveredOrder = createOrder(5, location);
        completedCourier.assignOrder(deliveredOrder).getOrElseThrow();
        deliveredOrder.assignOrder().getOrElseThrow();
        completedCourier.closeAssignment(deliveredOrder.getId()).getOrElseThrow();
        var completedDuplicate = Order.create(deliveredOrder.getId(), location, Volume.create(1).getValueOrThrow())
                .getValueOrThrow();

        var assignedOrder = createOrder(1, location);
        assignedOrder.assignOrder().getOrElseThrow();
        var completedOrder = createOrder(1, location);
        completedOrder.assignOrder().getOrElseThrow();
        completedOrder.completeOrder().getOrElseThrow();
        var assignedWithoutCouriers = createOrder(1, location);
        assignedWithoutCouriers.assignOrder().getOrElseThrow();

        return Stream.of(
                Arguments.of(
                        "Заказ обязателен для диспетчеризации",
                        null,
                        List.of(courierAt(5, 4, 5)),
                        GeneralErrors.valueIsRequired("order"),
                        null
                ),
                Arguments.of(
                        "Список курьеров обязателен для диспетчеризации",
                        createOrder(1, location),
                        null,
                        GeneralErrors.valueIsRequired("couriers"),
                        null
                ),
                Arguments.of(
                        "Пустой список курьеров возвращает бизнес-ошибку",
                        createOrder(1, location),
                        List.of(),
                        noSuitableCourier,
                        null
                ),
                Arguments.of(
                        "Полностью загруженные курьеры не могут принять заказ",
                        createOrder(1, location),
                        List.of(courierAt(5, 4, 20), courierAt(5, 5, 20)),
                        noSuitableCourier,
                        null
                ),
                Arguments.of(
                        "Нет курьера с достаточным свободным объёмом",
                        createOrder(6, location),
                        List.of(courierAt(5, 4, 15), courierAt(5, 5, 19)),
                        noSuitableCourier,
                        null
                ),
                Arguments.of(
                        "Заказ объёмом больше 20 литров нельзя распределить",
                        createOrder(21, location),
                        List.of(courierAt(5, 4, 0), courierAt(5, 5, 1)),
                        noSuitableCourier,
                        null
                ),
                Arguments.of(
                        "Максимальный объём заказа отклоняется без переполнения",
                        createOrder(Integer.MAX_VALUE, location),
                        List.of(courierAt(5, 4, 0), courierAt(5, 5, 1)),
                        noSuitableCourier,
                        null
                ),
                Arguments.of(
                        "Отсутствующий курьер в списке отклоняется без изменений",
                        createOrder(1, location),
                        Arrays.asList(courierAt(5, 4, 0), null),
                        GeneralErrors.valueIsRequired("courier"),
                        null
                ),
                Arguments.of(
                        "Уже назначенный заказ нельзя распределить повторно",
                        assignedOrder,
                        List.of(courierAt(5, 4, 5)),
                        alreadyAssigned,
                        alreadyAssigned
                ),
                Arguments.of(
                        "Завершённый заказ нельзя распределить",
                        completedOrder,
                        List.of(courierAt(5, 4, 5)),
                        alreadyCompleted,
                        alreadyCompleted
                ),
                Arguments.of(
                        "Без курьеров назначенный заказ остаётся без изменений",
                        assignedWithoutCouriers,
                        List.of(),
                        noSuitableCourier,
                        alreadyAssigned
                ),
                Arguments.of(
                        "Курьер не получает повторно заказ с тем же ID",
                        duplicateOrder,
                        List.of(assignedCourier),
                        noSuitableCourier,
                        null
                ),
                Arguments.of(
                        "Курьер не получает повторно заказ из завершённого назначения",
                        completedDuplicate,
                        List.of(completedCourier),
                        noSuitableCourier,
                        null
                )
        );
    }

    private static void assertAssignment(Order order, Courier courier, int expectedVolume) {
        assertEquals(Volume.create(expectedVolume).getValueOrThrow(), courier.getVolume());
        var assignment = courier.getAssignments().get(order.getId());
        assertNotNull(assignment);
        assertEquals(order.getId(), assignment.orderId());
        assertEquals(order.getVolume(), assignment.volume());
        assertEquals(order.getLocation(), assignment.location());
        assertEquals(AssignmentStatus.ASSIGNED, assignment.status());
        assertOrderState(order, Order.Errors.orderAlreadyAssigned());
    }

    private static void assertCouriersState(
            List<Courier> couriers,
            Courier winner,
            List<Volume> originalVolumes,
            List<Map<UUID, AssignmentSnapshot>> originalAssignments,
            List<Location> originalLocations
    ) {
        for (int i = 0; i < couriers.size(); i++) {
            var courier = couriers.get(i);
            var assignments = courier.getAssignments();
            assertEquals(originalLocations.get(i), courier.getLocation());
            if (courier == winner) {
                assertEquals(originalAssignments.get(i).size() + 1, assignments.size());
                assertTrue(assignments.entrySet().containsAll(originalAssignments.get(i).entrySet()));
            } else {
                assertEquals(originalVolumes.get(i), courier.getVolume());
                assertEquals(originalAssignments.get(i), assignments);
            }
        }
    }

    private static void assertOrderState(Order order, Error expectedOrderAssignmentError) {
        if (order == null) {
            return;
        }
        var result = order.assignOrder();
        if (expectedOrderAssignmentError == null) {
            assertTrue(result.isSuccess());
        } else {
            assertTrue(result.isFailure());
            assertEquals(expectedOrderAssignmentError, result.getError());
        }
    }

    private static Courier courierAt(int horizontalCoordinate, int verticalCoordinate, int initialVolume) {
        var courier = Courier.create("Courier", Location.mustCreate(horizontalCoordinate, verticalCoordinate))
                .getValueOrThrow();
        if (initialVolume > 0) {
            var order = createOrder(initialVolume, courier.getLocation());
            courier.assignOrder(order).getOrElseThrow();
            order.assignOrder().getOrElseThrow();
        }
        return courier;
    }

    private static Order createOrder(int volume, Location location) {
        return Order.create(UUID.randomUUID(), location, Volume.create(volume).getValueOrThrow()).getValueOrThrow();
    }
}
