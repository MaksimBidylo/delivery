package microarch.delivery.core.domain.model.courier;

import libs.errs.Error;
import libs.errs.GeneralErrors;
import microarch.delivery.core.domain.model.kernel.Location;
import microarch.delivery.core.domain.model.kernel.Volume;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.UUID;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AssignmentTest {

    @ParameterizedTest(name = "{0}")
    @MethodSource("restorationFailureCases")
    void testRestorationFailureCases(String description, UUID id, AssignmentStatus status, Error expectedError) {
        var result = Assignment.restore(
                id, UUID.randomUUID(), Volume.create(1).getValueOrThrow(), Location.mustCreate(5, 5), status
        );

        assertTrue(result.isFailure());
        assertEquals(expectedError, result.getError());
    }

    private static Stream<Arguments> restorationFailureCases() {
        return Stream.of(
                Arguments.of(
                        "Восстановление требует ID назначения",
                        null,
                        AssignmentStatus.ASSIGNED,
                        GeneralErrors.valueIsRequired("id")
                ),
                Arguments.of(
                        "Восстановление отклоняет пустой UUID назначения",
                        new UUID(0, 0),
                        AssignmentStatus.ASSIGNED,
                        GeneralErrors.valueIsRequired("id")
                ),
                Arguments.of(
                        "Восстановление требует сохранённый статус назначения",
                        UUID.randomUUID(),
                        null,
                        GeneralErrors.valueIsRequired("status")
                )
        );
    }

    @Test
    void initializesUniqueEntityIds() {
        var volume = Volume.create(1).getValueOrThrow();
        var location = Location.mustCreate(5, 5);
        var first = Assignment.create(UUID.randomUUID(), volume, location).getValueOrThrow();
        var second = Assignment.create(UUID.randomUUID(), volume, location).getValueOrThrow();

        assertNotNull(first.getId());
        assertNotNull(second.getId());
        assertNotEquals(first.getId(), second.getId());
        assertNotEquals(first, second);
    }

    @Test
    void rejectsMissingCourierLocation() {
        var assignment = Assignment.create(UUID.randomUUID(), Volume.create(1).getValueOrThrow(),
                Location.mustCreate(5, 5)).getValueOrThrow();

        var result = assignment.completeAssignment(null);

        assertTrue(result.isFailure());
        assertEquals(GeneralErrors.valueIsRequired("couriersLocation"), result.getError());
    }

    @ParameterizedTest
    @CsvSource({
            "5, 5, true",
            "4, 5, true",
            "6, 5, true",
            "5, 4, true",
            "5, 6, true",
            "5, 7, false",
            "6, 6, false"
    })
    void completesOnlyWithinOneCell(int courierX, int courierY, boolean expectedSuccess) {
        var assignment = Assignment.create(UUID.randomUUID(), Volume.create(1).getValueOrThrow(),
                Location.mustCreate(5, 5)).getValueOrThrow();

        var result = assignment.completeAssignment(Location.mustCreate(courierX, courierY));

        assertEquals(expectedSuccess, result.isSuccess());
        if (!expectedSuccess) {
            assertEquals("value.must.be.less.or.equal", result.getError().getCode());
        }
        if (expectedSuccess) {
            assertEquals(AssignmentStatus.COMPLETED, assignment.getStatus());
        }
    }
}
