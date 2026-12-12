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

class CreateOrderCommandTest {

    @Test
    void testSuccessfulCase() {
        var id = UUID.randomUUID();

        var result = CreateOrderCommand.create(id, "Россия", "Москва", "Тверская", "10", "42", 5);

        assertTrue(result.isSuccess());
        var command = result.getValue();
        assertEquals(id, command.getOrderId());
        assertEquals("Россия", command.getCountry());
        assertEquals("Москва", command.getCity());
        assertEquals("Тверская", command.getStreet());
        assertEquals("10", command.getHouse());
        assertEquals("42", command.getApartment());
        assertEquals(5, command.getVolume());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("failureCases")
    void testFailureCases(
            String description,
            UUID orderId,
            String country,
            String city,
            String street,
            String house,
            String apartment,
            String field
    ) {
        var result = CreateOrderCommand.create(orderId, country, city, street, house, apartment, 5);

        assertTrue(result.isFailure());
        assertEquals(GeneralErrors.valueIsRequired(field), result.getError());
    }

    private static Stream<Arguments> failureCases() {
        var id = UUID.randomUUID();
        return Stream.of(
                Arguments.of(
                        "Фабрика возвращает ошибку для null в orderId",
                        null,
                        "Россия",
                        "Москва",
                        "Тверская",
                        "10",
                        "42",
                        "orderId"
                ),
                Arguments.of(
                        "Фабрика возвращает ошибку для пустого UUID",
                        new UUID(0, 0),
                        "Россия",
                        "Москва",
                        "Тверская",
                        "10",
                        "42",
                        "orderId"
                ),
                Arguments.of(
                        "Фабрика возвращает ошибку для null в country",
                        id,
                        null,
                        "Москва",
                        "Тверская",
                        "10",
                        "42",
                        "country"
                ),
                Arguments.of(
                        "Фабрика возвращает ошибку для null в city",
                        id,
                        "Россия",
                        null,
                        "Тверская",
                        "10",
                        "42",
                        "city"
                ),
                Arguments.of(
                        "Фабрика возвращает ошибку для null в street",
                        id,
                        "Россия",
                        "Москва",
                        null,
                        "10",
                        "42",
                        "street"
                ),
                Arguments.of(
                        "Фабрика возвращает ошибку для null в house",
                        id,
                        "Россия",
                        "Москва",
                        "Тверская",
                        null,
                        "42",
                        "house"
                ),
                Arguments.of(
                        "Фабрика возвращает ошибку для null в apartment",
                        id,
                        "Россия",
                        "Москва",
                        "Тверская",
                        "10",
                        null,
                        "apartment"
                )
        );
    }
}
