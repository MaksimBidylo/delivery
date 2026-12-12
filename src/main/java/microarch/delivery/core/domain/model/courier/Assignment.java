package microarch.delivery.core.domain.model.courier;

import libs.ddd.BaseEntity;
import libs.errs.Error;
import libs.errs.GeneralErrors;
import libs.errs.Guard;
import libs.errs.Result;
import libs.errs.UnitResult;
import lombok.Getter;
import microarch.delivery.core.domain.model.kernel.Location;
import microarch.delivery.core.domain.model.kernel.Volume;

import java.util.UUID;

@Getter
public class Assignment extends BaseEntity<UUID> {

    private final UUID orderId;
    private final Volume volume;
    private final Location location;
    private AssignmentStatus status;

    private Assignment(UUID id, UUID orderId, Volume volume, Location location, AssignmentStatus status) {
        super(id);
        this.orderId = orderId;
        this.volume = volume;
        this.location = location;
        this.status = status;
    }

    public static Result<Assignment, Error> create(UUID orderId, Volume volume, Location location) {
        return restore(UUID.randomUUID(), orderId, volume, location, AssignmentStatus.ASSIGNED);
    }

    public static Result<Assignment, Error> restore(
            UUID id, UUID orderId, Volume volume, Location location, AssignmentStatus status
    ) {
        var err = Guard.againstNullOrEmpty(id, "id");
        if (err != null) {
            return Result.failure(err);
        }
        err = Guard.againstNullOrEmpty(orderId, "orderId");
        if (err != null) {
            return Result.failure(err);
        }
        if (volume == null) {
            return Result.failure(GeneralErrors.valueIsRequired("volume"));
        }
        if (location == null) {
            return Result.failure(GeneralErrors.valueIsRequired("location"));
        }
        if (status == null) {
            return Result.failure(GeneralErrors.valueIsRequired("status"));
        }
        return Result.success(new Assignment(id, orderId, volume, location, status));
    }

    public AssignmentSnapshot toSnapshot() {
        return new AssignmentSnapshot(getId(), orderId, volume, location, status);
    }

    public UnitResult<Error> completeAssignment(Location couriersLocation) {
        if (couriersLocation == null) {
            return UnitResult.failure(GeneralErrors.valueIsRequired("couriersLocation"));
        }
        var distance = couriersLocation.distanceTo(this.location);
        if (distance > 1) {
            return UnitResult.failure(GeneralErrors.valueMustBeLessOrEqual("distance", distance, 1));
        }
        this.status = AssignmentStatus.COMPLETED;
        return UnitResult.success();
    }

    public record AssignmentSnapshot(UUID id, UUID orderId, Volume volume, Location location, AssignmentStatus status) {
    }
}
