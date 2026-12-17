package microarch.delivery.core.application.command;

import libs.errs.Error;
import libs.errs.GeneralErrors;
import libs.errs.Result;
import lombok.RequiredArgsConstructor;
import microarch.delivery.core.domain.model.courier.Courier;
import microarch.delivery.core.domain.model.kernel.Location;
import microarch.delivery.core.ports.out.CourierRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class CreateCourierCommandHandlerImpl implements CreateCourierCommandHandler {

    private static final Location START_LOCATION = Location.mustCreate(1, 1);

    private final CourierRepository courierRepository;

    @Override
    @Transactional
    public Result<UUID, Error> handle(CreateCourierCommand command) {
        if (command == null) {
            return Result.failure(GeneralErrors.valueIsRequired("command"));
        }

        var courierResult = Courier.create(command.getName(), START_LOCATION);
        if (courierResult.isFailure()) {
            return Result.failure(courierResult.getError());
        }

        var courier = courierResult.getValue();
        courierRepository.add(courier);
        return Result.success(courier.getId());
    }
}
