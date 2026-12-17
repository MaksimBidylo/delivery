package microarch.delivery.adapters.in.http;

import lombok.RequiredArgsConstructor;
import microarch.delivery.adapters.in.http.api.CompleteOrderApi;
import microarch.delivery.adapters.in.http.api.CreateOrderApi;
import microarch.delivery.adapters.in.http.api.GetOrdersApi;
import microarch.delivery.adapters.in.http.model.CreateOrderResponse;
import microarch.delivery.adapters.in.http.model.Location;
import microarch.delivery.adapters.in.http.model.NewOrder;
import microarch.delivery.adapters.in.http.model.Order;
import microarch.delivery.core.application.command.CompleteOrderCommand;
import microarch.delivery.core.application.command.CompleteOrderCommandHandler;
import microarch.delivery.core.application.command.CreateOrderCommand;
import microarch.delivery.core.application.command.CreateOrderCommandHandler;
import microarch.delivery.core.application.query.GetNotCompletedOrdersQuery;
import microarch.delivery.core.application.query.GetNotCompletedOrdersQueryHandler;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

import static microarch.delivery.adapters.in.http.HttpResults.requireSuccess;
import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.CREATED;

@RestController
@RequiredArgsConstructor
public class OrderController implements CreateOrderApi, CompleteOrderApi, GetOrdersApi {

    private final CreateOrderCommandHandler createOrderHandler;
    private final CompleteOrderCommandHandler completeOrderHandler;
    private final GetNotCompletedOrdersQueryHandler getOrdersHandler;

    @Override
    public ResponseEntity<CreateOrderResponse> createOrder(NewOrder newOrder) {
        var address = newOrder.getAddress();
        var command = requireSuccess(CreateOrderCommand.create(
                newOrder.getId(), address.getCountry(), address.getCity(), address.getStreet(),
                address.getHouse(), address.getApartment(), newOrder.getVolume()
        ), BAD_REQUEST);
        var result = createOrderHandler.handle(command);
        if (result.isFailure()) {
            var unknownAddress = result.getError().equals(CreateOrderCommandHandler.Errors.addressNotFound());
            requireSuccess(result, unknownAddress ? BAD_REQUEST : CONFLICT);
        }
        return ResponseEntity.status(CREATED).body(new CreateOrderResponse(command.getOrderId()));
    }

    @Override
    public ResponseEntity<Void> completeOrder(UUID courierId, UUID orderId) {
        var command = requireSuccess(CompleteOrderCommand.create(courierId, orderId), BAD_REQUEST);
        requireSuccess(completeOrderHandler.handle(command), CONFLICT);
        return ResponseEntity.ok().build();
    }

    @Override
    public ResponseEntity<List<Order>> getOrders() {
        var orders = requireSuccess(getOrdersHandler.handle(new GetNotCompletedOrdersQuery()), BAD_REQUEST);
        return ResponseEntity.ok(orders.stream()
                .map(order -> new Order(order.id(),
                        new Location(order.location().horizontalCoordinate(), order.location().verticalCoordinate())))
                .toList());
    }
}
