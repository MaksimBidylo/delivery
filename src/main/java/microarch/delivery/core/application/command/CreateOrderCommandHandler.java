package microarch.delivery.core.application.command;

import libs.errs.Error;
import libs.errs.UnitResult;

import java.util.UUID;

public interface CreateOrderCommandHandler {

    UnitResult<Error> handle(CreateOrderCommand command);

    class Errors {
        public static Error addressNotFound() {
            return Error.of("address.not.found", "Не удалось определить координаты по адресу");
        }

        public static Error orderAlreadyExists(UUID orderId) {
            return Error.of("order.already.exists", "Заказ с ID " + orderId + " уже существует");
        }
    }
}
