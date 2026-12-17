package microarch.delivery.core.application.command;

import libs.errs.GeneralErrors;
import microarch.delivery.core.domain.model.courier.Courier;
import microarch.delivery.core.domain.model.kernel.Location;
import microarch.delivery.core.ports.out.CourierRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

class CreateCourierCommandHandlerTest {

    private final CourierRepository repository = mock(CourierRepository.class);
    private final CreateCourierCommandHandler handler = new CreateCourierCommandHandlerImpl(repository);

    @Test
    void testSuccessfulCase() {
        var command = CreateCourierCommand.create("Мария").getValueOrThrow();

        var result = handler.handle(command);

        assertTrue(result.isSuccess());
        var savedCourier = ArgumentCaptor.forClass(Courier.class);
        verify(repository).add(savedCourier.capture());
        assertEquals(savedCourier.getValue().getId(), result.getValue());
        assertEquals(command.getName(), savedCourier.getValue().getName());
        assertEquals(Location.mustCreate(1, 1), savedCourier.getValue().getLocation());
    }

    @Test
    void testNullCommand() {
        var result = handler.handle(null);

        assertTrue(result.isFailure());
        assertEquals(GeneralErrors.valueIsRequired("command"), result.getError());
        verifyNoInteractions(repository);
    }
}
