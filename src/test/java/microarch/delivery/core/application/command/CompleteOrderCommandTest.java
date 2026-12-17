package microarch.delivery.core.application.command;

import libs.errs.GeneralErrors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.UUID;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CompleteOrderCommandTest {

    @Test
    void testSuccessfulCase() {
        var courierId = UUID.randomUUID();
        var orderId = UUID.randomUUID();

        var result = CompleteOrderCommand.create(courierId, orderId);

        assertTrue(result.isSuccess());
        assertEquals(courierId, result.getValue().getCourierId());
        assertEquals(orderId, result.getValue().getOrderId());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("failureCases")
    void testFailureCases(String description, UUID courierId, UUID orderId, String field) {
        var result = CompleteOrderCommand.create(courierId, orderId);

        assertTrue(result.isFailure());
        assertEquals(GeneralErrors.valueIsRequired(field), result.getError());
    }

    private static Stream<Arguments> failureCases() {
        var id = UUID.randomUUID();
        var emptyId = new UUID(0, 0);
        return Stream.of(
                Arguments.of(
                        "ID курьера не передан",
                        null,
                        id,
                        "courierId"
                ),
                Arguments.of(
                        "Вместо ID курьера передан пустой UUID",
                        emptyId,
                        id,
                        "courierId"
                ),
                Arguments.of(
                        "ID заказа не передан",
                        id,
                        null,
                        "orderId"
                ),
                Arguments.of(
                        "Вместо ID заказа передан пустой UUID",
                        id,
                        emptyId,
                        "orderId"
                )
        );
    }
}
