package microarch.delivery.core.application.command;

import libs.errs.GeneralErrors;
import microarch.delivery.core.domain.model.kernel.Location;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.UUID;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MoveCourierCommandTest {

    @Test
    void testSuccessfulCase() {
        var courierId = UUID.randomUUID();
        var location = Location.mustCreate(3, 7);

        var result = MoveCourierCommand.create(courierId, location);

        assertTrue(result.isSuccess());
        assertEquals(courierId, result.getValue().getCourierId());
        assertEquals(location, result.getValue().getLocation());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("failureCases")
    void testFailureCases(String description, UUID courierId, Location location, String field) {
        var result = MoveCourierCommand.create(courierId, location);

        assertTrue(result.isFailure());
        assertEquals(GeneralErrors.valueIsRequired(field), result.getError());
    }

    private static Stream<Arguments> failureCases() {
        var location = Location.mustCreate(3, 7);
        return Stream.of(
                Arguments.of(
                        "ID курьера не передан",
                        null,
                        location,
                        "courierId"
                ),
                Arguments.of(
                        "Вместо ID курьера передан пустой UUID",
                        new UUID(0, 0),
                        location,
                        "courierId"
                ),
                Arguments.of(
                        "Не указана точка назначения",
                        UUID.randomUUID(),
                        null,
                        "location"
                )
        );
    }
}
