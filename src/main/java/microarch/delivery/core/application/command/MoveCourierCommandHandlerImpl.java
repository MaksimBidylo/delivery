package microarch.delivery.core.application.command;

import libs.errs.Error;
import libs.errs.GeneralErrors;
import libs.errs.UnitResult;
import lombok.RequiredArgsConstructor;
import microarch.delivery.core.ports.out.CourierRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class MoveCourierCommandHandlerImpl implements MoveCourierCommandHandler {

    private final CourierRepository courierRepository;

    @Override
    @Transactional
    public UnitResult<Error> handle(MoveCourierCommand command) {
        if (command == null) {
            return UnitResult.failure(GeneralErrors.valueIsRequired("command"));
        }

        var courierId = command.getCourierId();
        var found = courierRepository.findById(courierId);
        if (found.isEmpty()) {
            return UnitResult.failure(GeneralErrors.notFound("courier", courierId));
        }

        var courier = found.get();
        return courier.move(command.getLocation())
                .onSuccess(() -> courierRepository.update(courier));
    }
}
