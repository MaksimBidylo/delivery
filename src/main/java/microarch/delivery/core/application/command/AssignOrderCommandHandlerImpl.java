package microarch.delivery.core.application.command;

import libs.errs.Error;
import libs.errs.GeneralErrors;
import libs.errs.UnitResult;
import lombok.RequiredArgsConstructor;
import microarch.delivery.core.domain.services.OrderDispatcher;
import microarch.delivery.core.ports.out.CourierRepository;
import microarch.delivery.core.ports.out.OrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AssignOrderCommandHandlerImpl implements AssignOrderCommandHandler {

    private final OrderRepository orderRepository;
    private final CourierRepository courierRepository;
    private final OrderDispatcher dispatcher;

    @Override
    @Transactional
    public UnitResult<Error> handle(AssignOrderCommand command) {
        if (command == null) {
            return UnitResult.failure(GeneralErrors.valueIsRequired("command"));
        }

        var foundOrder = orderRepository.findAnyCreated();
        if (foundOrder.isEmpty()) {
            return UnitResult.success();
        }

        var order = foundOrder.get();
        var dispatchResult = dispatcher.dispatch(order, courierRepository.findAll());
        if (dispatchResult.isFailure()) {
            return UnitResult.failure(dispatchResult.getError());
        }

        courierRepository.update(dispatchResult.getValue());
        orderRepository.update(order);
        return UnitResult.success();
    }
}
