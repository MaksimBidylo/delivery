package microarch.delivery.core.application.query;

import libs.errs.GeneralErrors;
import microarch.delivery.core.application.query.dto.CourierDto;
import microarch.delivery.core.application.query.dto.LocationDto;
import microarch.delivery.core.domain.model.courier.Courier;
import microarch.delivery.core.domain.model.kernel.Location;
import microarch.delivery.core.ports.out.CourierRepository;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class GetAllCouriersQueryHandlerTest {

    private final CourierRepository repository = mock(CourierRepository.class);
    private final GetAllCouriersQueryHandler handler = new GetAllCouriersQueryHandlerImpl(repository);

    @Test
    void testSuccessfulCase() {
        var first = Courier.create("Анна", Location.mustCreate(2, 5)).getValueOrThrow();
        var second = Courier.create("Иван", Location.mustCreate(7, 3)).getValueOrThrow();
        when(repository.findAll()).thenReturn(List.of(first, second));

        var result = handler.handle(new GetAllCouriersQuery());

        assertTrue(result.isSuccess());
        assertEquals(List.of(
                new CourierDto(first.getId(), first.getName(), new LocationDto(2, 5)),
                new CourierDto(second.getId(), second.getName(), new LocationDto(7, 3))
        ), result.getValue());
    }

    @Test
    void testNoCouriers() {
        when(repository.findAll()).thenReturn(List.of());

        var result = handler.handle(new GetAllCouriersQuery());

        assertTrue(result.isSuccess());
        assertTrue(result.getValue().isEmpty());
    }

    @Test
    void testNullQuery() {
        var result = handler.handle(null);

        assertTrue(result.isFailure());
        assertEquals(GeneralErrors.valueIsRequired("query"), result.getError());
        verifyNoInteractions(repository);
    }
}
