package microarch.delivery.core.application.command;

import libs.errs.GeneralErrors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CreateCourierCommandTest {

    @Test
    void testSuccessfulCase() {
        var result = CreateCourierCommand.create("Иван");

        assertTrue(result.isSuccess());
        assertEquals("Иван", result.getValue().getName());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("failureCases")
    void testFailureCases(String description, String name) {
        var result = CreateCourierCommand.create(name);

        assertTrue(result.isFailure());
        assertEquals(GeneralErrors.valueIsRequired("name"), result.getError());
    }

    private static Stream<Arguments> failureCases() {
        return Stream.of(
                Arguments.of(
                        "Имя курьера не передано",
                        null
                ),
                Arguments.of(
                        "Имя курьера пустое",
                        ""
                ),
                Arguments.of(
                        "Имя курьера состоит из пробелов",
                        "   "
                )
        );
    }
}
