package microarch.delivery.core.application.command;

import libs.errs.GeneralErrors;
import microarch.delivery.core.domain.model.kernel.Location;
import microarch.delivery.core.domain.model.kernel.Volume;
import microarch.delivery.core.domain.model.order.Order;
import microarch.delivery.core.domain.model.order.OrderStatus;
import microarch.delivery.core.ports.out.GeoService;
import microarch.delivery.core.ports.out.OrderRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;

import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class CreateOrderCommandHandlerTest {

    private final OrderRepository repository = mock(OrderRepository.class);
    private final GeoService geoService = mock(GeoService.class);
    private final CreateOrderCommandHandler handler = new CreateOrderCommandHandlerImpl(repository, geoService);

    @ParameterizedTest(name = "{0}")
    @MethodSource("successfulCases")
    void testSuccessfulCases(String description, CreateOrderCommand command) {
        when(repository.findById(command.getOrderId())).thenReturn(Optional.empty());
        var location = Location.mustCreate(7, 2);
        when(geoService.getLocation(command.getAddress())).thenReturn(Optional.of(location));

        var result = handler.handle(command);

        assertTrue(result.isSuccess());
        var savedOrder = ArgumentCaptor.forClass(Order.class);
        verify(repository).add(savedOrder.capture());
        assertCreatedOrder(command, savedOrder.getValue(), location);
    }

    private static Stream<Arguments> successfulCases() {
        return Stream.of(
                Arguments.of(
                        "Обработчик сохраняет новый заказ с переданным ID и минимальным объёмом",
                        createCommand(UUID.randomUUID(), 1)
                ),
                Arguments.of(
                        "Обработчик передаёт максимальный объём без потери значения",
                        createCommand(UUID.randomUUID(), Integer.MAX_VALUE)
                )
        );
    }

    @Test
    void testNullCommand() {
        var result = handler.handle(null);

        assertTrue(result.isFailure());
        assertEquals(GeneralErrors.valueIsRequired("command"), result.getError());
        verifyNoInteractions(repository, geoService);
    }

    @Test
    void rejectsUnknownAddress() {
        var command = createCommand(UUID.randomUUID(), 5);
        when(geoService.getLocation(command.getAddress())).thenReturn(Optional.empty());

        var result = handler.handle(command);

        assertEquals(CreateOrderCommandHandler.Errors.addressNotFound(), result.getError());
        verify(repository, never()).add(any());
    }

    @Test
    void doesNotSaveOrderWhenGeoFails() {
        var command = createCommand(UUID.randomUUID(), 5);
        var failure = new IllegalStateException("Geo unavailable");
        when(geoService.getLocation(command.getAddress())).thenThrow(failure);

        assertSame(failure, assertThrows(IllegalStateException.class, () -> handler.handle(command)));
        verify(repository, never()).add(any());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("duplicateCases")
    void testDuplicateCases(String description, Order existing) {
        var command = createCommand(existing.getId(), 20);
        var originalStatus = existing.getStatus();
        when(repository.findById(command.getOrderId())).thenReturn(Optional.of(existing));

        var result = handler.handle(command);

        assertTrue(result.isFailure());
        assertEquals(CreateOrderCommandHandler.Errors.orderAlreadyExists(existing.getId()), result.getError());
        assertEquals(originalStatus, existing.getStatus());
        verifyNoInteractions(geoService);
        verify(repository, never()).add(any(Order.class));
    }

    private static Stream<Arguments> duplicateCases() {
        return Stream.of(
                Arguments.of(
                        "Повторная команда для нового заказа не сохраняет его заново",
                        createOrder(OrderStatus.CREATED)
                ),
                Arguments.of(
                        "Повторная команда не сбрасывает назначенный заказ",
                        createOrder(OrderStatus.ASSIGNED)
                ),
                Arguments.of(
                        "Повторная команда не сбрасывает завершённый заказ",
                        createOrder(OrderStatus.COMPLETED)
                )
        );
    }

    @Test
    void testRepositoryFailure() {
        var command = createCommand(UUID.randomUUID(), 5);
        var failure = new IllegalStateException("Database unavailable");
        when(geoService.getLocation(command.getAddress())).thenReturn(Optional.of(Location.mustCreate(3, 8)));
        when(repository.findById(command.getOrderId())).thenReturn(Optional.empty());
        doThrow(failure).when(repository).add(any(Order.class));

        var actual = assertThrows(IllegalStateException.class, () -> handler.handle(command));

        assertSame(failure, actual);
    }

    private static CreateOrderCommand createCommand(UUID orderId, int volume) {
        return CreateOrderCommand.create(orderId, "Россия", "Москва", "Тверская", "10", "42", volume)
                .getValueOrThrow();
    }

    private static Order createOrder(OrderStatus status) {
        var order = Order.create(UUID.randomUUID(), Location.mustCreate(3, 8), Volume.create(5).getValueOrThrow())
                .getValueOrThrow();
        if (status != OrderStatus.CREATED) {
            order.assignOrder().getOrElseThrow();
        }
        if (status == OrderStatus.COMPLETED) {
            order.completeOrder().getOrElseThrow();
        }
        return order;
    }

    private static void assertCreatedOrder(CreateOrderCommand command, Order order, Location location) {
        assertNotNull(order);
        assertEquals(command.getOrderId(), order.getId());
        assertEquals(command.getVolume(), order.getVolume());
        assertEquals(OrderStatus.CREATED, order.getStatus());
        assertEquals(location, order.getLocation());
    }
}
