package microarch.delivery.core.application.command;

import libs.errs.GeneralErrors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.UUID;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CreateOrderCommandTest {

    @Test
    void testSuccessfulCase() {
        var id = UUID.randomUUID();

        var result = CreateOrderCommand.create(id, "Россия", "Москва", "Тверская", "10", "42", 5);

        assertTrue(result.isSuccess());
        var command = result.getValue();
        assertEquals(id, command.getOrderId());
        var address = command.getAddress();
        assertEquals("Россия", address.getCountry());
        assertEquals("Москва", address.getCity());
        assertEquals("Тверская", address.getStreet());
        assertEquals("10", address.getHouse());
        assertEquals("42", address.getApartment());
        assertEquals(5, command.getVolume().getValue());
    }

    @ParameterizedTest
    @MethodSource("invalidOrderIds")
    void testInvalidOrderId(UUID orderId) {
        var result = CreateOrderCommand.create(orderId, "Россия", "Москва", "Тверская", "10", "42", 5);

        assertTrue(result.isFailure());
        assertEquals(GeneralErrors.valueIsRequired("orderId"), result.getError());
    }

    private static Stream<UUID> invalidOrderIds() {
        return Stream.of(null, new UUID(0, 0));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "\t"})
    void testMissingAddressField(String missing) {
        var id = UUID.randomUUID();
        assertEquals(GeneralErrors.valueIsRequired("country"),
                CreateOrderCommand.create(id, missing, "Москва", "Тверская", "10", "42", 5).getError());
        assertEquals(GeneralErrors.valueIsRequired("city"),
                CreateOrderCommand.create(id, "Россия", missing, "Тверская", "10", "42", 5).getError());
        assertEquals(GeneralErrors.valueIsRequired("street"),
                CreateOrderCommand.create(id, "Россия", "Москва", missing, "10", "42", 5).getError());
        assertEquals(GeneralErrors.valueIsRequired("house"),
                CreateOrderCommand.create(id, "Россия", "Москва", "Тверская", missing, "42", 5).getError());
        assertEquals(GeneralErrors.valueIsRequired("apartment"),
                CreateOrderCommand.create(id, "Россия", "Москва", "Тверская", "10", missing, 5).getError());
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 0})
    void testInvalidVolume(int volume) {
        var result = CreateOrderCommand.create(UUID.randomUUID(), "Россия", "Москва", "Тверская", "10", "42", volume);

        assertTrue(result.isFailure());
        assertEquals(GeneralErrors.valueMustBeGreaterThan("volume", volume, 0), result.getError());
    }
}
