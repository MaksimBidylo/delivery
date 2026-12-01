package microarch.delivery.core.domain.services;

import libs.errs.Error;
import libs.errs.GeneralErrors;
import libs.errs.UnitResult;
import microarch.delivery.core.domain.model.courier.Courier;
import microarch.delivery.core.domain.model.order.Order;

public final class OrderDispatcher {

    public UnitResult<Error> dispatch(Order order, Courier courier) {
        if (courier == null) {
            return UnitResult.failure(GeneralErrors.valueIsRequired("courier"));
        }
        var courierValidation = courier.canAssignOrder(order);
        if (courierValidation.isFailure()) {
            return courierValidation;
        }
        var orderResult = order.assignOrder();
        if (orderResult.isFailure()) {
            return orderResult;
        }
        return courier.assignOrder(order);
    }
}
