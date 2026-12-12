package microarch.delivery.core.domain.services;

import libs.errs.Error;
import libs.errs.GeneralErrors;
import libs.errs.Result;
import microarch.delivery.core.domain.model.courier.Courier;
import microarch.delivery.core.domain.model.order.Order;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public final class OrderDispatcher {

    public Result<Courier, Error> dispatch(Order order, List<Courier> couriers) {
        if (order == null) {
            return Result.failure(GeneralErrors.valueIsRequired("order"));
        }
        if (couriers == null) {
            return Result.failure(GeneralErrors.valueIsRequired("couriers"));
        }
        if (couriers.isEmpty()) {
            return Result.failure(Errors.noSuitableCourier());
        }

        Courier winner = null;
        int shortestDistance = Integer.MAX_VALUE;
        for (var courier : couriers) {
            if (courier == null) {
                return Result.failure(GeneralErrors.valueIsRequired("courier"));
            }
            if (courier.canAssignOrder(order).isFailure()) {
                continue;
            }
            var distance = courier.getLocation().distanceTo(order.getLocation());
            if (distance < shortestDistance) {
                winner = courier;
                shortestDistance = distance;
            }
        }
        if (winner == null) {
            return Result.failure(Errors.noSuitableCourier());
        }

        var orderResult = order.assignOrder();
        if (orderResult.isFailure()) {
            return Result.failure(orderResult.getError());
        }
        var courierResult = winner.assignOrder(order);
        if (courierResult.isFailure()) {
            return Result.failure(courierResult.getError());
        }
        return Result.success(winner);
    }

    public static class Errors {
        public static Error noSuitableCourier() {
            return Error.of(
                    "courier.not.available",
                    "Нет курьера, который может принять заказ"
            );
        }
    }
}
