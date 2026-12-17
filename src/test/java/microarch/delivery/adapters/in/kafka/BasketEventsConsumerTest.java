package microarch.delivery.adapters.in.kafka;

import microarch.delivery.core.application.command.CreateOrderCommandHandlerImpl;
import microarch.delivery.core.domain.model.kernel.Address;
import microarch.delivery.core.domain.model.kernel.Location;
import microarch.delivery.core.domain.model.order.Order;
import microarch.delivery.core.ports.out.GeoService;
import microarch.delivery.core.ports.out.OrderRepository;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import queues.basket.events.BasketEventsProto;
import queues.basket.events.BasketEventsProto.BasketConfirmedIntegrationEvent;

import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class BasketEventsConsumerTest {

    private static final UUID BASKET_ID = UUID.randomUUID();
    private static final BasketConfirmedIntegrationEvent EVENT = BasketConfirmedIntegrationEvent.newBuilder()
            .setBasketId(BASKET_ID.toString())
            .setAddress(BasketEventsProto.Address.newBuilder()
                    .setCountry("Россия").setCity("Москва").setStreet("Тверская").setHouse("10").setApartment("42"))
            .setVolume(5)
            .build();

    private final OrderRepository orders = mock(OrderRepository.class);
    private final GeoService geo = mock(GeoService.class);
    private final BasketEventsConsumer consumer = new BasketEventsConsumer(new CreateOrderCommandHandlerImpl(orders, geo));

    @Test
    void createsOneOrderOnRepeatedDelivery() {
        var address = Address.create("Россия", "Москва", "Тверская", "10", "42").getValueOrThrow();
        var location = Location.mustCreate(7, 2);
        when(geo.getLocation(address)).thenReturn(Optional.of(location));
        var record = record(EVENT.toByteArray());

        consumer.consume(record);
        var saved = ArgumentCaptor.forClass(Order.class);
        verify(orders).add(saved.capture());
        var order = saved.getValue();
        assertEquals(BASKET_ID, order.getId());
        assertEquals(5, order.getVolume().getValue());
        assertEquals(location, order.getLocation());

        when(orders.findById(BASKET_ID)).thenReturn(Optional.of(order));
        consumer.consume(record);

        verify(orders).add(any());
        verify(geo).getLocation(address);
    }

    @ParameterizedTest
    @MethodSource("invalidMessages")
    void skipsInvalidMessages(byte[] value) {
        consumer.consume(record(value));

        verifyNoInteractions(orders, geo);
    }

    private static Stream<byte[]> invalidMessages() {
        return Stream.of(
                null,
                new byte[]{-1},
                EVENT.toBuilder().setBasketId("invalid").build().toByteArray(),
                EVENT.toBuilder().setBasketId("1-2-3-4-5").build().toByteArray(),
                EVENT.toBuilder().clearAddress().build().toByteArray(),
                EVENT.toBuilder().setVolume(0).build().toByteArray()
        );
    }

    @Test
    void skipsUnknownAddress() {
        when(geo.getLocation(any())).thenReturn(Optional.empty());

        consumer.consume(record(EVENT.toByteArray()));

        verify(geo).getLocation(any());
        verify(orders, never()).add(any());
    }

    @Test
    void propagatesInfrastructureFailureForRetry() {
        when(geo.getLocation(any())).thenThrow(new IllegalStateException("Geo unavailable"));

        assertThrows(IllegalStateException.class, () -> consumer.consume(record(EVENT.toByteArray())));
        verify(orders, never()).add(any());
    }

    private static ConsumerRecord<String, byte[]> record(byte[] value) {
        return new ConsumerRecord<>("basket.events", 0, 1L, null, value);
    }
}
