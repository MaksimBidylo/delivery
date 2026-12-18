package microarch.delivery.core.application.command;

import libs.errs.Error;
import libs.errs.GeneralErrors;
import libs.errs.UnitResult;
import lombok.RequiredArgsConstructor;
import microarch.delivery.core.domain.model.order.Order;
import microarch.delivery.core.ports.out.GeoService;
import microarch.delivery.core.ports.out.OrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CreateOrderCommandHandlerImpl implements CreateOrderCommandHandler {

    private final OrderRepository orderRepository;
    private final GeoService geoService;

    @Override
    @Transactional
    public UnitResult<Error> handle(CreateOrderCommand command) {
        if (command == null) {
            return UnitResult.failure(GeneralErrors.valueIsRequired("command"));
        }

        var orderId = command.getOrderId();
        if (orderRepository.findById(orderId).isPresent()) {
            return UnitResult.failure(Errors.orderAlreadyExists(orderId));
        }

        var location = geoService.getLocation(command.getAddress());
        if (location.isEmpty()) {
            return UnitResult.failure(Errors.addressNotFound());
        }

        var orderResult = Order.create(orderId, location.get(), command.getVolume());
        if (orderResult.isFailure()) {
            return UnitResult.failure(orderResult.getError());
        }

        orderRepository.add(orderResult.getValue());
        return UnitResult.success();
    }
}
