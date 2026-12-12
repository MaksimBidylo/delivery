package microarch.delivery.core.application.command;

import libs.errs.Error;
import libs.errs.GeneralErrors;
import libs.errs.UnitResult;
import lombok.RequiredArgsConstructor;
import microarch.delivery.core.domain.model.kernel.Location;
import microarch.delivery.core.domain.model.kernel.Volume;
import microarch.delivery.core.domain.model.order.Order;
import microarch.delivery.core.ports.out.OrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.concurrent.ThreadLocalRandom;

@Service
@RequiredArgsConstructor
public class CreateOrderCommandHandlerImpl implements CreateOrderCommandHandler {

    private final OrderRepository orderRepository;

    @Override
    @Transactional
    public UnitResult<Error> handle(CreateOrderCommand command) {
        if (command == null) {
            return UnitResult.failure(GeneralErrors.valueIsRequired("command"));
        }

        var volumeResult = Volume.create(command.getVolume());
        if (volumeResult.isFailure()) {
            return UnitResult.failure(volumeResult.getError());
        }

        var orderResult = Order.create(command.getOrderId(), randomLocation(), volumeResult.getValue());
        if (orderResult.isFailure()) {
            return UnitResult.failure(orderResult.getError());
        }

        var order = orderResult.getValue();
        if (orderRepository.findById(order.getId()).isPresent()) {
            return UnitResult.failure(Errors.orderAlreadyExists(order.getId()));
        }

        orderRepository.add(order);
        return UnitResult.success();
    }

    private static Location randomLocation() {
        var random = ThreadLocalRandom.current();
        return Location.mustCreate(
                random.nextInt(Location.MIN_COORDINATE, Location.MAX_COORDINATE + 1),
                random.nextInt(Location.MIN_COORDINATE, Location.MAX_COORDINATE + 1)
        );
    }

}
