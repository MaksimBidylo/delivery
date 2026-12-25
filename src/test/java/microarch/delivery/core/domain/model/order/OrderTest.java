package microarch.delivery.core.domain.model.order;

import libs.errs.Error;
import libs.errs.GeneralErrors;
import microarch.delivery.core.domain.model.kernel.Location;
import microarch.delivery.core.domain.model.kernel.Volume;
import microarch.delivery.core.domain.model.order.events.OrderAssignedDomainEvent;
import microarch.delivery.core.domain.model.order.events.OrderCompletedDomainEvent;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.UUID;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OrderTest {

    @Nested
    class Creation {

        @ParameterizedTest
        @ValueSource(ints = {1, Integer.MAX_VALUE})
        void createsOrderWithPositiveVolume(int value) {
            var id = UUID.randomUUID();
            var location = Location.mustCreate(5, 5);
            var volume = Volume.create(value).getValueOrThrow();

            var result = Order.create(id, location, volume);

            assertTrue(result.isSuccess());
            var order = result.getValue();
            assertEquals(id, order.getId());
            assertEquals(location, order.getLocation());
            assertEquals(volume, order.getVolume());
            assertTrue(order.getDomainEvents().isEmpty());
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("invalidArguments")
        void rejectsInvalidArguments(
                String description,
                UUID id,
                Location location,
                Volume volume,
                Error expectedError
        ) {
            var result = Order.create(id, location, volume);

            assertTrue(result.isFailure());
            assertEquals(expectedError, result.getError());
        }

        private static Stream<Arguments> invalidArguments() {
            var id = UUID.randomUUID();
            var location = Location.mustCreate(5, 5);
            var volume = Volume.create(1).getValueOrThrow();
            return Stream.of(
                    Arguments.of(
                            "Заказ нельзя создать без ID",
                            null,
                            location,
                            volume,
                            GeneralErrors.valueIsRequired("id")
                    ),
                    Arguments.of(
                            "Заказ нельзя создать с пустым UUID",
                            new UUID(0, 0),
                            location,
                            volume,
                            GeneralErrors.valueIsRequired("id")
                    ),
                    Arguments.of(
                            "Заказ нельзя создать без местоположения",
                            id,
                            null,
                            volume,
                            GeneralErrors.valueIsRequired("location")
                    ),
                    Arguments.of(
                            "Заказ нельзя создать без объёма",
                            id,
                            location,
                            null,
                            GeneralErrors.valueIsRequired("volume")
                    ),
                    Arguments.of(
                            "Заказ нельзя создать с нулевым объёмом",
                            id,
                            location,
                            Volume.ZERO_VOLUME,
                            GeneralErrors.valueMustBeGreaterThan("volume", 0, 0)
                    )
            );
        }
    }

    @Nested
    class Assignment {

        @Test
        void assignsCreatedOrder() {
            var order = createOrder();

            var result = order.assignOrder();

            assertTrue(result.isSuccess());
            assertEquals(Order.Errors.orderAlreadyAssigned(), order.assignOrder().getError());
            assertEquals(1, order.getDomainEvents().size());
            var event = assertInstanceOf(OrderAssignedDomainEvent.class, order.getDomainEvents().getFirst());
            assertEquals(order.getId(), event.getOrderId());
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("failureCases")
        void rejectsAssignmentWithoutChangingStatus(
                String description,
                Order order,
                Error expectedError
        ) {
            var result = order.assignOrder();

            assertTrue(result.isFailure());
            assertEquals(expectedError, result.getError());
            assertEquals(expectedError, order.assignOrder().getError());
        }

        private static Stream<Arguments> failureCases() {
            return Stream.of(
                    Arguments.of(
                            "Уже назначенный заказ нельзя назначить повторно",
                            assignedOrder(),
                            Order.Errors.orderAlreadyAssigned()
                    ),
                    Arguments.of(
                            "Завершённый заказ нельзя назначить",
                            completedOrder(),
                            Order.Errors.orderAlreadyCompleted()
                    )
            );
        }
    }

    @Nested
    class Completion {

        @Test
        void completesAssignedOrder() {
            var order = assignedOrder();
            order.clearDomainEvents();

            var result = order.completeOrder();

            assertTrue(result.isSuccess());
            assertEquals(Order.Errors.orderAlreadyCompleted(), order.completeOrder().getError());
            assertEquals(1, order.getDomainEvents().size());
            var event = assertInstanceOf(OrderCompletedDomainEvent.class, order.getDomainEvents().getFirst());
            assertEquals(order.getId(), event.getOrderId());
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("failureCases")
        void rejectsCompletionWithoutChangingStatus(
                String description,
                Order order,
                Error expectedError
        ) {
            var result = order.completeOrder();

            assertTrue(result.isFailure());
            assertEquals(expectedError, result.getError());
            assertEquals(expectedError, order.completeOrder().getError());
        }

        private static Stream<Arguments> failureCases() {
            return Stream.of(
                    Arguments.of(
                            "Неназначенный заказ нельзя завершить",
                            createOrder(),
                            Order.Errors.orderShouldBeAssigned()
                    ),
                    Arguments.of(
                            "Завершённый заказ нельзя завершить повторно",
                            completedOrder(),
                            Order.Errors.orderAlreadyCompleted()
                    )
            );
        }
    }

    private static Order createOrder() {
        return Order.create(UUID.randomUUID(), Location.mustCreate(5, 5), Volume.create(1).getValueOrThrow())
                .getValueOrThrow();
    }

    private static Order assignedOrder() {
        var order = createOrder();
        order.assignOrder().getOrElseThrow();
        return order;
    }

    private static Order completedOrder() {
        var order = assignedOrder();
        order.completeOrder().getOrElseThrow();
        return order;
    }
}
