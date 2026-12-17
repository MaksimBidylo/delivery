package microarch.delivery.adapters.in.http;

import lombok.RequiredArgsConstructor;
import microarch.delivery.adapters.in.http.api.CreateCourierApi;
import microarch.delivery.adapters.in.http.api.GetCouriersApi;
import microarch.delivery.adapters.in.http.api.MoveCourierApi;
import microarch.delivery.adapters.in.http.model.Courier;
import microarch.delivery.adapters.in.http.model.CreateCourierResponse;
import microarch.delivery.adapters.in.http.model.Location;
import microarch.delivery.adapters.in.http.model.NewCourier;
import microarch.delivery.core.application.command.CreateCourierCommand;
import microarch.delivery.core.application.command.CreateCourierCommandHandler;
import microarch.delivery.core.application.command.MoveCourierCommand;
import microarch.delivery.core.application.command.MoveCourierCommandHandler;
import microarch.delivery.core.application.query.GetAllCouriersQuery;
import microarch.delivery.core.application.query.GetAllCouriersQueryHandler;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

import static microarch.delivery.adapters.in.http.HttpResults.requireSuccess;
import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.CREATED;

@RestController
@RequiredArgsConstructor
public class CourierController implements CreateCourierApi, MoveCourierApi, GetCouriersApi {

    private final CreateCourierCommandHandler createCourierHandler;
    private final MoveCourierCommandHandler moveCourierHandler;
    private final GetAllCouriersQueryHandler getCouriersHandler;

    @Override
    public ResponseEntity<CreateCourierResponse> createCourier(NewCourier newCourier) {
        var command = requireSuccess(CreateCourierCommand.create(newCourier.getName()), BAD_REQUEST);
        var courierId = requireSuccess(createCourierHandler.handle(command), CONFLICT);
        return ResponseEntity.status(CREATED).body(new CreateCourierResponse(courierId));
    }

    @Override
    public ResponseEntity<Void> moveCourier(UUID courierId, Location location) {
        var command = requireSuccess(MoveCourierCommand.create(courierId, location.getX(), location.getY()), BAD_REQUEST);
        requireSuccess(moveCourierHandler.handle(command), CONFLICT);
        return ResponseEntity.ok().build();
    }

    @Override
    public ResponseEntity<List<Courier>> getCouriers() {
        var couriers = requireSuccess(getCouriersHandler.handle(new GetAllCouriersQuery()), BAD_REQUEST);
        return ResponseEntity.ok(couriers.stream()
                .map(courier -> new Courier(courier.id(), courier.name(),
                        new Location(courier.location().horizontalCoordinate(), courier.location().verticalCoordinate())))
                .toList());
    }
}
