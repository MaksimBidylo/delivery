package microarch.delivery.core.application.command;

import libs.ddd.DomainEventPublisher;
import libs.errs.Error;
import libs.errs.GeneralErrors;
import libs.errs.UnitResult;
import lombok.RequiredArgsConstructor;
import microarch.delivery.core.ports.out.CourierRepository;
import microarch.delivery.core.ports.out.OrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class CompleteOrderCommandHandlerImpl implements CompleteOrderCommandHandler {

    private final CourierRepository courierRepository;
    private final OrderRepository orderRepository;
    private final DomainEventPublisher domainEventPublisher;

    @Override
    @Transactional
    public UnitResult<Error> handle(CompleteOrderCommand command) {
        if (command == null) {
            return UnitResult.failure(GeneralErrors.valueIsRequired("command"));
        }

        var courierId = command.getCourierId();
        var foundCourier = courierRepository.findById(courierId);
        if (foundCourier.isEmpty()) {
            return UnitResult.failure(GeneralErrors.notFound("courier", courierId));
        }

        var orderId = command.getOrderId();
        var foundOrder = orderRepository.findById(orderId);
        if (foundOrder.isEmpty()) {
            return UnitResult.failure(GeneralErrors.notFound("order", orderId));
        }

        var courier = foundCourier.get();
        var assignmentResult = courier.closeAssignment(orderId);
        if (assignmentResult.isFailure()) {
            return assignmentResult;
        }

        var order = foundOrder.get();
        var orderResult = order.completeOrder();
        if (orderResult.isFailure()) {
            return orderResult;
        }

        courierRepository.update(courier);
        orderRepository.update(order);
        domainEventPublisher.publish(List.of(order));
        return UnitResult.success();
    }
}
