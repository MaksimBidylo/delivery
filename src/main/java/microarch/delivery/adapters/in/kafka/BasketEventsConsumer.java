package microarch.delivery.adapters.in.kafka;

import com.google.protobuf.InvalidProtocolBufferException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import microarch.delivery.core.application.command.CreateOrderCommand;
import microarch.delivery.core.application.command.CreateOrderCommandHandler;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import queues.basket.events.BasketEventsProto.BasketConfirmedIntegrationEvent;

import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
public class BasketEventsConsumer {

    private final CreateOrderCommandHandler createOrderHandler;

    @KafkaListener(topics = "${app.kafka.basket-events-topic}")
    public void consume(ConsumerRecord<String, byte[]> record) {
        if (record.value() == null) {
            reject(record, "Пустое сообщение");
            return;
        }

        BasketConfirmedIntegrationEvent event;
        UUID orderId;
        try {
            event = BasketConfirmedIntegrationEvent.parseFrom(record.value());
            orderId = UUID.fromString(event.getBasketId());
        } catch (InvalidProtocolBufferException | IllegalArgumentException ex) {
            reject(record, "Некорректный Protobuf или basket_id");
            return;
        }
        if (!orderId.toString().equalsIgnoreCase(event.getBasketId())) {
            reject(record, "Некорректный формат basket_id");
            return;
        }

        var address = event.getAddress();
        var command = CreateOrderCommand.create(
                orderId,
                address.getCountry(),
                address.getCity(),
                address.getStreet(),
                address.getHouse(),
                address.getApartment(),
                event.getVolume()
        );
        if (command.isFailure()) {
            reject(record, command.getError().getCode());
            return;
        }

        var result = createOrderHandler.handle(command.getValue());
        if (result.isFailure() && !result.getError().equals(CreateOrderCommandHandler.Errors.orderAlreadyExists(orderId))) {
            reject(record, result.getError().getCode());
        }
    }

    private static void reject(ConsumerRecord<String, byte[]> record, String reason) {
        log.warn("Пропущено событие {}-{} offset={} — {}", record.topic(), record.partition(), record.offset(), reason);
    }
}
