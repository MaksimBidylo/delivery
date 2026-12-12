package microarch.delivery.core.application.command;

import libs.errs.GeneralErrors;
import microarch.delivery.core.domain.model.courier.Courier;
import microarch.delivery.core.domain.model.kernel.Location;
import microarch.delivery.core.ports.out.CourierRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

class MoveCourierCommandHandlerTest {

    private final CourierRepository repository = mock(CourierRepository.class);
    private final MoveCourierCommandHandler handler = new MoveCourierCommandHandlerImpl(repository);

    @ParameterizedTest(name = "{0}")
    @MethodSource("successfulCases")
    void testSuccessfulCases(String description, Location destination) {
        var courier = createCourier();
        var command = MoveCourierCommand.create(courier.getId(), destination).getValueOrThrow();

        var result = handler.handle(command);

        assertTrue(result.isSuccess());
        verify(repository).update(same(courier));
        assertEquals(destination, courier.getLocation());
    }

    private static Stream<Arguments> successfulCases() {
        return Stream.of(
                Arguments.of(
                        "Курьер переходит в соседнюю клетку",
                        Location.mustCreate(4, 6)
                ),
                Arguments.of(
                        "Курьер остаётся в текущей клетке",
                        Location.mustCreate(4, 5)
                )
        );
    }

    @Test
    void testNullCommand() {
        var result = handler.handle(null);

        assertTrue(result.isFailure());
        assertEquals(GeneralErrors.valueIsRequired("command"), result.getError());
        verifyNoInteractions(repository);
    }

    @Test
    void testCourierNotFound() {
        var id = UUID.randomUUID();
        var command = MoveCourierCommand.create(id, Location.mustCreate(4, 6)).getValueOrThrow();
        when(repository.findById(id)).thenReturn(Optional.empty());

        var result = handler.handle(command);

        assertTrue(result.isFailure());
        assertEquals(GeneralErrors.notFound("courier", id), result.getError());
        verify(repository).findById(id);
        verifyNoMoreInteractions(repository);
    }

    @Test
    void testInvalidMove() {
        var courier = createCourier();
        var destination = Location.mustCreate(4, 7);
        var command = MoveCourierCommand.create(courier.getId(), destination).getValueOrThrow();

        var result = handler.handle(command);

        assertTrue(result.isFailure());
        assertEquals(GeneralErrors.valueMustBeLessOrEqual("distance", 2, 1), result.getError());
        verify(repository).findById(courier.getId());
        verifyNoMoreInteractions(repository);
    }

    private Courier createCourier() {
        var courier = Courier.create("Мария", Location.mustCreate(4, 5)).getValueOrThrow();
        when(repository.findById(courier.getId())).thenReturn(Optional.of(courier));
        return courier;
    }
}
