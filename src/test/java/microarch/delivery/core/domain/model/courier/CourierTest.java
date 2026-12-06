package microarch.delivery.core.domain.model.courier;

import libs.errs.Error;
import libs.errs.GeneralErrors;
import microarch.delivery.core.domain.model.kernel.Assignment.AssignmentSnapshot;
import microarch.delivery.core.domain.model.kernel.AssignmentStatus;
import microarch.delivery.core.domain.model.kernel.Location;
import microarch.delivery.core.domain.model.kernel.Volume;
import microarch.delivery.core.domain.model.order.Order;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CourierTest {

    @Nested
    class Creation {

        @Test
        void createsCourier() {
            var name = "Courier";
            var location = Location.mustCreate(5, 5);

            var result = Courier.create(name, location);

            assertTrue(result.isSuccess());
            var courier = result.getValue();
            assertNotNull(courier.getId());
            assertEquals(name, courier.getName());
            assertEquals(location, courier.getLocation());
            assertEquals(Volume.ZERO_VOLUME, courier.getVolume());
            assertTrue(courier.getAssignments().isEmpty());
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("invalidArguments")
        void rejectsInvalidArguments(
                String description,
                String name,
                Location location,
                Error expectedError
        ) {
            var result = Courier.create(name, location);

            assertTrue(result.isFailure());
            assertEquals(expectedError, result.getError());
        }

        private static Stream<Arguments> invalidArguments() {
            var location = Location.mustCreate(5, 5);
            return Stream.of(
                    Arguments.of(
                            "Имя курьера обязательно",
                            null,
                            location,
                            GeneralErrors.valueIsRequired("name")
                    ),
                    Arguments.of(
                            "Пустое имя курьера отклоняется",
                            "",
                            location,
                            GeneralErrors.valueIsRequired("name")
                    ),
                    Arguments.of(
                            "Имя курьера из пробелов отклоняется",
                            "   ",
                            location,
                            GeneralErrors.valueIsRequired("name")
                    ),
                    Arguments.of(
                            "Местоположение курьера обязательно",
                            "Courier",
                            null,
                            GeneralErrors.valueIsRequired("location")
                    )
            );
        }
    }

    @Nested
    class Restoration {

        @ParameterizedTest(name = "{0}")
        @MethodSource("failureCases")
        void testFailureCases(
                String description,
                UUID id,
                Volume volume,
                Collection<AssignmentSnapshot> assignments,
                Error expectedError
        ) {
            var result = Courier.restore(id, "Courier", Location.mustCreate(5, 5), volume, assignments);

            assertTrue(result.isFailure());
            assertEquals(expectedError, result.getError());
        }

        private static Stream<Arguments> failureCases() {
            var id = UUID.randomUUID();
            var snapshot = courierWithVolume(5).getAssignments().values().iterator().next();
            return Stream.of(
                    Arguments.of(
                            "Восстановление требует ID курьера",
                            null,
                            Volume.ZERO_VOLUME,
                            List.of(),
                            GeneralErrors.valueIsRequired("id")
                    ),
                    Arguments.of(
                            "Восстановление отклоняет пустой UUID курьера",
                            new UUID(0, 0),
                            Volume.ZERO_VOLUME,
                            List.of(),
                            GeneralErrors.valueIsRequired("id")
                    ),
                    Arguments.of(
                            "Восстановление требует текущую загрузку",
                            id,
                            null,
                            List.of(),
                            GeneralErrors.valueIsRequired("volume")
                    ),
                    Arguments.of(
                            "Восстановление отклоняет загрузку больше 20 литров",
                            id,
                            Volume.create(21).getValueOrThrow(),
                            List.of(),
                            Courier.Errors.tooMuchVolume()
                    ),
                    Arguments.of(
                            "Восстановление требует коллекцию назначений",
                            id,
                            Volume.ZERO_VOLUME,
                            null,
                            GeneralErrors.valueIsRequired("assignments")
                    ),
                    Arguments.of(
                            "Загрузка должна совпадать с суммой активных назначений",
                            id,
                            Volume.create(5).getValueOrThrow(),
                            List.of(),
                            GeneralErrors.valueIsInvalid("volume", 5)
                    ),
                    Arguments.of(
                            "Восстановление отклоняет повторное назначение одного заказа",
                            id,
                            Volume.create(5).getValueOrThrow(),
                            List.of(snapshot, snapshot),
                            Order.Errors.orderAlreadyAssigned()
                    ),
                    Arguments.of(
                            "Коллекция назначений не может содержать null",
                            id,
                            Volume.ZERO_VOLUME,
                            Collections.singletonList(null),
                            GeneralErrors.valueIsRequired("assignment")
                    )
            );
        }

        @Test
        void testIndependentAssignments() {
            var original = courierWithVolume(5);
            var originalAssignments = original.getAssignments();
            var snapshots = new ArrayList<>(originalAssignments.values());
            var restored = Courier.restore(
                    original.getId(), original.getName(), original.getLocation(), original.getVolume(), snapshots
            ).getValueOrThrow();
            var orderId = originalAssignments.keySet().iterator().next();

            snapshots.clear();
            restored.closeAssignment(orderId).getOrElseThrow();

            assertEquals(originalAssignments, original.getAssignments());
            assertEquals(Volume.create(5).getValueOrThrow(), original.getVolume());
            assertEquals(Volume.ZERO_VOLUME, restored.getVolume());
            assertEquals(AssignmentStatus.COMPLETED, restored.getAssignments().get(orderId).status());
        }
    }

    @Nested
    class Assignment {

        @ParameterizedTest(name = "{0}")
        @MethodSource("successfulCases")
        void assignsOrderWithoutChangingOrderStatus(
                String description,
                Courier courier,
                Order order,
                int expectedVolume
        ) {
            var result = courier.assignOrder(order);

            assertTrue(result.isSuccess());
            assertEquals(Volume.create(expectedVolume).getValueOrThrow(), courier.getVolume());
            assertTrue(order.assignOrder().isSuccess());
        }

        private static Stream<Arguments> successfulCases() {
            var location = Location.mustCreate(5, 5);
            return Stream.of(
                    Arguments.of(
                            "Назначение заказа пустому курьеру не меняет статус заказа",
                            courierWithVolume(0),
                            createOrder(1, location),
                            1
                    ),
                    Arguments.of(
                            "Пустой курьер может принять заказ на 20 литров",
                            courierWithVolume(0),
                            createOrder(20, location),
                            20
                    ),
                    Arguments.of(
                            "Новый заказ заполняет оставшиеся 15 литров",
                            courierWithVolume(5),
                            createOrder(15, location),
                            20
                    )
            );
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("failureCases")
        void rejectsAssignmentWithoutChangingState(
                String description,
                Courier courier,
                Order order,
                Error expectedError
        ) {
            var originalVolume = courier.getVolume();

            var result = courier.assignOrder(order);

            assertTrue(result.isFailure());
            assertEquals(expectedError, result.getError());
            assertEquals(originalVolume, courier.getVolume());
            if (order != null) {
                assertTrue(order.assignOrder().isSuccess());
            }
        }

        private static Stream<Arguments> failureCases() {
            var location = Location.mustCreate(5, 5);
            var tooMuchVolume = Courier.Errors.tooMuchVolume();

            var assignedCourier = courierWithVolume(0);
            var assignedOrder = createOrder(5, location);
            assignedCourier.assignOrder(assignedOrder).getOrElseThrow();
            var duplicateOrder = Order.create(assignedOrder.getId(), location, Volume.create(1).getValueOrThrow())
                    .getValueOrThrow();

            var completedCourier = courierWithVolume(0);
            var completedOrder = createOrder(5, location);
            completedCourier.assignOrder(completedOrder).getOrElseThrow();
            completedCourier.closeAssignment(completedOrder.getId()).getOrElseThrow();
            var completedDuplicate = Order.create(completedOrder.getId(), location, Volume.create(1).getValueOrThrow())
                    .getValueOrThrow();

            return Stream.of(
                    Arguments.of(
                            "Отсутствующий заказ нельзя назначить курьеру",
                            courierWithVolume(0),
                            null,
                            GeneralErrors.valueIsRequired("order")
                    ),
                    Arguments.of(
                            "Объём одного заказа превышает вместимость курьера",
                            courierWithVolume(0),
                            createOrder(21, location),
                            tooMuchVolume
                    ),
                    Arguments.of(
                            "Суммарный объём заказов превышает вместимость курьера",
                            courierWithVolume(5),
                            createOrder(16, location),
                            tooMuchVolume
                    ),
                    Arguments.of(
                            "Полностью загруженный курьер не принимает новый заказ",
                            courierWithVolume(20),
                            createOrder(1, location),
                            tooMuchVolume
                    ),
                    Arguments.of(
                            "Максимальный объём заказа отклоняется без переполнения",
                            courierWithVolume(1),
                            createOrder(Integer.MAX_VALUE, location),
                            tooMuchVolume
                    ),
                    Arguments.of(
                            "Курьер не принимает повторно заказ с тем же ID",
                            assignedCourier,
                            duplicateOrder,
                            Order.Errors.orderAlreadyAssigned()
                    ),
                    Arguments.of(
                            "Курьер не принимает заказ из завершённого назначения",
                            completedCourier,
                            completedDuplicate,
                            Order.Errors.orderAlreadyAssigned()
                    )
            );
        }
    }

    @Nested
    class Completion {

        @ParameterizedTest(name = "{0}")
        @MethodSource("successfulCases")
        void completesAssignment(
                String description,
                Courier courier,
                UUID orderId,
                int expectedVolume
        ) {
            var result = courier.closeAssignment(orderId);

            assertTrue(result.isSuccess());
            assertEquals(Volume.create(expectedVolume).getValueOrThrow(), courier.getVolume());
        }

        private static Stream<Arguments> successfulCases() {
            var fullCourier = courierWithVolume(0);
            var fullOrder = createOrder(20, Location.mustCreate(5, 6));
            fullCourier.assignOrder(fullOrder).getOrElseThrow();

            var partialCourier = courierWithVolume(15);
            var partialOrder = createOrder(5, partialCourier.getLocation());
            partialCourier.assignOrder(partialOrder).getOrElseThrow();

            var remainingCourier = courierWithVolume(0);
            var firstOrder = createOrder(5, remainingCourier.getLocation());
            var remainingOrder = createOrder(15, remainingCourier.getLocation());
            remainingCourier.assignOrder(firstOrder).getOrElseThrow();
            remainingCourier.assignOrder(remainingOrder).getOrElseThrow();
            remainingCourier.closeAssignment(firstOrder.getId()).getOrElseThrow();

            return Stream.of(
                    Arguments.of(
                            "Завершение соседнего заказа освобождает весь объём",
                            fullCourier,
                            fullOrder.getId(),
                            0
                    ),
                    Arguments.of(
                            "Завершение одного заказа сохраняет объём остальных",
                            partialCourier,
                            partialOrder.getId(),
                            15
                    ),
                    Arguments.of(
                            "Завершение последнего заказа освобождает весь объём",
                            remainingCourier,
                            remainingOrder.getId(),
                            0
                    )
            );
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("failureCases")
        void rejectsCompletionWithoutChangingState(
                String description,
                Courier courier,
                UUID orderId,
                Error expectedError
        ) {
            var originalVolume = courier.getVolume();

            var result = courier.closeAssignment(orderId);

            assertTrue(result.isFailure());
            assertEquals(expectedError, result.getError());
            assertEquals(originalVolume, courier.getVolume());
            assertEquals(expectedError, courier.closeAssignment(orderId).getError());
            assertEquals(originalVolume, courier.getVolume());
        }

        private static Stream<Arguments> failureCases() {
            var nonOwner = courierWithVolume(20);
            var owner = courierWithVolume(0);
            var foreignOrder = createOrder(5, owner.getLocation());
            owner.assignOrder(foreignOrder).getOrElseThrow();

            var completedCourier = courierWithVolume(0);
            var completedOrder = createOrder(20, completedCourier.getLocation());
            completedCourier.assignOrder(completedOrder).getOrElseThrow();
            completedCourier.closeAssignment(completedOrder.getId()).getOrElseThrow();

            var partiallyCompletedCourier = courierWithVolume(15);
            var partialOrder = createOrder(5, partiallyCompletedCourier.getLocation());
            partiallyCompletedCourier.assignOrder(partialOrder).getOrElseThrow();
            partiallyCompletedCourier.closeAssignment(partialOrder.getId()).getOrElseThrow();

            var distantCourier = courierWithVolume(0);
            var distantOrder = createOrder(20, Location.mustCreate(5, 7));
            distantCourier.assignOrder(distantOrder).getOrElseThrow();

            return Stream.of(
                    Arguments.of(
                            "ID заказа обязателен для завершения назначения",
                            courierWithVolume(0),
                            null,
                            GeneralErrors.valueIsRequired("orderId")
                    ),
                    Arguments.of(
                            "Пустой UUID заказа отклоняется при завершении",
                            courierWithVolume(0),
                            new UUID(0, 0),
                            GeneralErrors.valueIsRequired("orderId")
                    ),
                    Arguments.of(
                            "Курьер не может завершить чужое назначение",
                            nonOwner,
                            foreignOrder.getId(),
                            GeneralErrors.notFound("assignment", foreignOrder.getId())
                    ),
                    Arguments.of(
                            "Повторное завершение назначения отклоняется",
                            completedCourier,
                            completedOrder.getId(),
                            Courier.Errors.assignmentAlreadyCompleted()
                    ),
                    Arguments.of(
                            "Повторное завершение не уменьшает объём остальных заказов",
                            partiallyCompletedCourier,
                            partialOrder.getId(),
                            Courier.Errors.assignmentAlreadyCompleted()
                    ),
                    Arguments.of(
                            "Назначение дальше одного шага нельзя завершить",
                            distantCourier,
                            distantOrder.getId(),
                            Courier.Errors.distanceFarFromAssignmentLocation()
                    )
            );
        }
    }

    @Nested
    class Movement {

        @ParameterizedTest(name = "{0}")
        @MethodSource("successfulCases")
        void movesCourier(
                String description,
                Courier courier,
                Location destination
        ) {
            var originalVolume = courier.getVolume();
            var originalAssignments = courier.getAssignments();

            var result = courier.move(destination);

            assertTrue(result.isSuccess());
            assertEquals(destination, courier.getLocation());
            assertEquals(originalVolume, courier.getVolume());
            assertEquals(originalAssignments, courier.getAssignments());
        }

        private static Stream<Arguments> successfulCases() {
            return Stream.of(
                    Arguments.of(
                            "Курьер перемещается на одну клетку влево",
                            courierWithVolume(0),
                            Location.mustCreate(4, 5)
                    ),
                    Arguments.of(
                            "Курьер перемещается на одну клетку вправо",
                            courierWithVolume(5),
                            Location.mustCreate(6, 5)
                    ),
                    Arguments.of(
                            "Курьер перемещается на одну клетку вверх",
                            courierWithVolume(5),
                            Location.mustCreate(5, 4)
                    ),
                    Arguments.of(
                            "Полностью загруженный курьер может переместиться вниз",
                            courierWithVolume(20),
                            Location.mustCreate(5, 6)
                    ),
                    Arguments.of(
                            "Курьер может остаться в текущей клетке",
                            courierWithVolume(5),
                            Location.mustCreate(5, 5)
                    )
            );
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("failureCases")
        void rejectsMovementWithoutChangingState(
                String description,
                Courier courier,
                Location destination,
                Error expectedError
        ) {
            var originalLocation = courier.getLocation();
            var originalVolume = courier.getVolume();
            var originalAssignments = courier.getAssignments();

            var result = courier.move(destination);

            assertTrue(result.isFailure());
            assertEquals(expectedError, result.getError());
            assertEquals(originalLocation, courier.getLocation());
            assertEquals(originalVolume, courier.getVolume());
            assertEquals(originalAssignments, courier.getAssignments());
        }

        private static Stream<Arguments> failureCases() {
            var tooFar = GeneralErrors.valueMustBeLessOrEqual("distance", 2, 1);
            return Stream.of(
                    Arguments.of(
                            "Место назначения обязательно для движения",
                            courierWithVolume(5),
                            null,
                            GeneralErrors.valueIsRequired("location")
                    ),
                    Arguments.of(
                            "Движение на две клетки отклоняется",
                            courierWithVolume(5),
                            Location.mustCreate(5, 7),
                            tooFar
                    ),
                    Arguments.of(
                            "Движение по диагонали отклоняется",
                            courierWithVolume(5),
                            Location.mustCreate(6, 6),
                            tooFar
                    ),
                    Arguments.of(
                            "Движение на десять клеток отклоняется",
                            courierWithVolume(5),
                            Location.mustCreate(10, 10),
                            GeneralErrors.valueMustBeLessOrEqual("distance", 10, 1)
                    )
            );
        }
    }

    @Nested
    class AssignmentsAccess {

        @Test
        void returnsUnmodifiableAssignments() {
            var courier = courierWithVolume(0);
            var order = createOrder(5, courier.getLocation());
            courier.assignOrder(order).getOrElseThrow();

            var assignments = courier.getAssignments();

            assertEquals(Set.of(order.getId()), assignments.keySet());
            var snapshot = assignments.get(order.getId());
            assertNotNull(snapshot);
            assertNotNull(snapshot.id());
            assertEquals(order.getId(), snapshot.orderId());
            assertEquals(order.getVolume(), snapshot.volume());
            assertEquals(order.getLocation(), snapshot.location());
            assertEquals(AssignmentStatus.ASSIGNED, snapshot.status());
            assertThrows(UnsupportedOperationException.class, () -> assignments.remove(order.getId()));
            assertThrows(UnsupportedOperationException.class, () -> assignments.put(UUID.randomUUID(), snapshot));
            assertEquals(Set.of(order.getId()), courier.getAssignments().keySet());
        }

        @Test
        void keepsSnapshotsIndependentOfCourierChanges() {
            var courier = courierWithVolume(0);
            var order = createOrder(5, courier.getLocation());
            courier.assignOrder(order).getOrElseThrow();
            var assignments = courier.getAssignments();
            var snapshot = assignments.get(order.getId());

            var additionalOrder = createOrder(1, courier.getLocation());
            courier.assignOrder(additionalOrder).getOrElseThrow();
            courier.closeAssignment(order.getId()).getOrElseThrow();

            assertEquals(Set.of(order.getId()), assignments.keySet());
            assertEquals(AssignmentStatus.ASSIGNED, snapshot.status());
            var updatedAssignments = courier.getAssignments();
            assertEquals(Set.of(order.getId(), additionalOrder.getId()), updatedAssignments.keySet());
            var updatedSnapshot = updatedAssignments.get(order.getId());
            assertEquals(AssignmentStatus.COMPLETED, updatedSnapshot.status());
            assertEquals(snapshot.id(), updatedSnapshot.id());
        }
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
