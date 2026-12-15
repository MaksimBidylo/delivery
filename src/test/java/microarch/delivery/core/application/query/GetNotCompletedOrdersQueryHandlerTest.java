package microarch.delivery.core.application.query;

import libs.errs.GeneralErrors;
import microarch.delivery.core.application.query.dto.LocationDto;
import microarch.delivery.core.application.query.dto.OrderDto;
import microarch.delivery.core.domain.model.kernel.Location;
import microarch.delivery.core.domain.model.kernel.Volume;
import microarch.delivery.core.domain.model.order.Order;
import microarch.delivery.core.ports.out.OrderRepository;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class GetNotCompletedOrdersQueryHandlerTest {

    private final OrderRepository repository = mock(OrderRepository.class);
    private final GetNotCompletedOrdersQueryHandler handler = new GetNotCompletedOrdersQueryHandlerImpl(repository);

    @Test
    void testSuccessfulCase() {
        var created = createOrder(2, 5);
        var assigned = createOrder(7, 3);
        assigned.assignOrder().getOrElseThrow();
        when(repository.findAllNotCompleted()).thenReturn(List.of(created, assigned));

        var result = handler.handle(new GetNotCompletedOrdersQuery());

        assertTrue(result.isSuccess());
        assertEquals(List.of(
                new OrderDto(created.getId(), new LocationDto(2, 5)),
                new OrderDto(assigned.getId(), new LocationDto(7, 3))
        ), result.getValue());
    }

    @Test
    void testNoOrders() {
        when(repository.findAllNotCompleted()).thenReturn(List.of());

        var result = handler.handle(new GetNotCompletedOrdersQuery());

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

    private static Order createOrder(int x, int y) {
        return Order.create(UUID.randomUUID(), Location.mustCreate(x, y), Volume.create(5).getValueOrThrow())
                .getValueOrThrow();
    }
}
