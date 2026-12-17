package microarch.delivery.core.application.command;

import libs.errs.Error;
import libs.errs.UnitResult;

import java.util.UUID;

public interface CreateOrderCommandHandler {

    UnitResult<Error> handle(CreateOrderCommand command);

    class Errors {
        public static Error orderAlreadyExists(UUID orderId) {
            return Error.of("order.already.exists", "Заказ с ID " + orderId + " уже существует");
        }
    }
}
