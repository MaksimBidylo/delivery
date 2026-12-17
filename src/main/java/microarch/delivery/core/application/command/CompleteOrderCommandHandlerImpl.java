package microarch.delivery.core.application.command;

import libs.errs.Error;
import libs.errs.GeneralErrors;
import libs.errs.UnitResult;
import lombok.RequiredArgsConstructor;
import microarch.delivery.core.ports.out.CourierRepository;
import microarch.delivery.core.ports.out.OrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CompleteOrderCommandHandlerImpl implements CompleteOrderCommandHandler {

    private final CourierRepository courierRepository;
    private final OrderRepository orderRepository;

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
        return UnitResult.success();
    }
}
