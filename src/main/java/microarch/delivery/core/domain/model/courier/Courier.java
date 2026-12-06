package microarch.delivery.core.domain.model.courier;

import libs.ddd.Aggregate;
import libs.errs.Error;
import libs.errs.GeneralErrors;
import libs.errs.Guard;
import libs.errs.Result;
import libs.errs.UnitResult;
import lombok.Getter;
import microarch.delivery.core.domain.model.kernel.AssignmentStatus;
import microarch.delivery.core.domain.model.kernel.Assignment;
import microarch.delivery.core.domain.model.kernel.Assignment.AssignmentSnapshot;
import microarch.delivery.core.domain.model.kernel.Location;
import microarch.delivery.core.domain.model.kernel.Volume;
import microarch.delivery.core.domain.model.order.Order;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class Courier extends Aggregate<UUID> {

    private static final Volume MAX_VOLUME = Volume.create(20).getValueOrThrow();

    @Getter
    private String name;
    @Getter
    private Location location;
    @Getter
    private Volume volume;
    private final Map<UUID, Assignment> assignments = new HashMap<>();

    private Courier(UUID id, String name, Location location, Volume volume) {
        super(id);
        this.name = name;
        this.location = location;
        this.volume = volume;
    }

    public static Result<Courier, Error> create(String name, Location location) {
        return restore(UUID.randomUUID(), name, location, Volume.ZERO_VOLUME, List.of());
    }

    public static Result<Courier, Error> restore(
            UUID id, String name, Location location, Volume volume, Collection<AssignmentSnapshot> assignments
    ) {
        var err = Guard.againstNullOrEmpty(id, "id");
        if (err != null) {
            return Result.failure(err);
        }
        err = Guard.againstNullOrEmpty(name, "name");
        if (err != null) {
            return Result.failure(err);
        }
        if (location == null) {
            return Result.failure(GeneralErrors.valueIsRequired("location"));
        }
        if (volume == null) {
            return Result.failure(GeneralErrors.valueIsRequired("volume"));
        }
        if (volume.getValue() > MAX_VOLUME.getValue()) {
            return Result.failure(Errors.tooMuchVolume());
        }
        if (assignments == null) {
            return Result.failure(GeneralErrors.valueIsRequired("assignments"));
        }

        var courier = new Courier(id, name, location, volume);
        long assignedVolume = 0;
        for (var snapshot : assignments) {
            if (snapshot == null) {
                return Result.failure(GeneralErrors.valueIsRequired("assignment"));
            }
            var assignmentResult = Assignment.restore(
                    snapshot.id(), snapshot.orderId(), snapshot.volume(), snapshot.location(), snapshot.status()
            );
            if (assignmentResult.isFailure()) {
                return Result.failure(assignmentResult.getError());
            }
            if (courier.assignments.putIfAbsent(snapshot.orderId(), assignmentResult.getValue()) != null) {
                return Result.failure(Order.Errors.orderAlreadyAssigned());
            }
            if (snapshot.status() == AssignmentStatus.ASSIGNED) {
                assignedVolume += snapshot.volume().getValue();
            }
        }
        if (assignedVolume != volume.getValue()) {
            return Result.failure(GeneralErrors.valueIsInvalid("volume", volume.getValue()));
        }
        return Result.success(courier);
    }

    public Map<UUID, AssignmentSnapshot> getAssignments() {
        var snapshots = new HashMap<UUID, AssignmentSnapshot>();
        assignments.forEach((orderId, assignment) -> snapshots.put(orderId, assignment.toSnapshot()));
        return Map.copyOf(snapshots);
    }

    private boolean isOrderWithinMaxVolume(Volume orderVolume) {
        return volume.sumFitsWithin(orderVolume, MAX_VOLUME);
    }

    public UnitResult<Error> canAssignOrder(Order order) {
        if (order == null) {
            return UnitResult.failure(GeneralErrors.valueIsRequired("order"));
        }
        if (!isOrderWithinMaxVolume(order.getVolume())) {
            return UnitResult.failure(Errors.tooMuchVolume());
        }
        if (assignments.containsKey(order.getId())) {
            return UnitResult.failure(Order.Errors.orderAlreadyAssigned());
        }
        return UnitResult.success();
    }

    public UnitResult<Error> assignOrder(Order order) {
        var validationResult = canAssignOrder(order);
        if (validationResult.isFailure()) {
            return validationResult;
        }
        var volumeResult = this.volume.increase(order.getVolume());
        if (volumeResult.isFailure()) {
            return UnitResult.failure(volumeResult.getError());
        }
        var assignmentResult = Assignment.create(order.getId(), order.getVolume(), order.getLocation());
        if (assignmentResult.isFailure()) {
            return UnitResult.failure(assignmentResult.getError());
        }
        this.assignments.put(order.getId(), assignmentResult.getValue());
        this.volume = volumeResult.getValue();
        return UnitResult.success();
    }

    public UnitResult<Error> closeAssignment(UUID orderId) {
        var err = Guard.againstNullOrEmpty(orderId, "orderId");
        if (err != null) {
            return UnitResult.failure(err);
        }
        var assignment = assignments.get(orderId);
        if (assignment == null) {
            return UnitResult.failure(GeneralErrors.notFound("assignment", orderId));
        }
        if (assignment.getStatus() == AssignmentStatus.COMPLETED) {
            return UnitResult.failure(Errors.assignmentAlreadyCompleted());
        }
        var volumeResult = volume.decrease(assignment.getVolume());
        if (volumeResult.isFailure()) {
            return UnitResult.failure(volumeResult.getError());
        }
        var assignmentResult = assignment.completeAssignment(location);
        if (assignmentResult.isFailure()) {
            return UnitResult.failure(Errors.distanceFarFromAssignmentLocation());
        }
        volume = volumeResult.getValue();
        return UnitResult.success();
    }

    public UnitResult<Error> move(Location location) {
        if (location == null) {
            return UnitResult.failure(GeneralErrors.valueIsRequired("location"));
        }
        var distance = this.location.distanceTo(location);
        if (distance > 1) {
            return UnitResult.failure(GeneralErrors.valueMustBeLessOrEqual("distance", distance, 1));
        }
        this.location = location;
        return UnitResult.success();
    }

    public static class Errors {
        public static Error assignmentAlreadyCompleted() {
            return Error.of(
                    "assignment.status.is.already.completed",
                    "Назначение уже в статусе COMPLETED"
            );
        }

        public static Error tooMuchVolume() {
            return Error.of(
                    "order.volume.is.too.much",
                    "Объем заказа слишком большой для курьера"
            );
        }

        public static Error distanceFarFromAssignmentLocation() {
            return Error.of(
                    "assignment.location.is.too.far",
                    "Расстояние до пункта назначения не позволяет закрыть заказ"
            );
        }
    }


}
