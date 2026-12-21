package microarch.delivery.core.domain.model.order;

import libs.ddd.Aggregate;
import libs.errs.Error;
import libs.errs.GeneralErrors;
import libs.errs.Guard;
import libs.errs.Result;
import libs.errs.UnitResult;
import lombok.Getter;
import microarch.delivery.core.domain.model.kernel.Location;
import microarch.delivery.core.domain.model.kernel.Volume;
import microarch.delivery.core.domain.model.order.events.OrderAssignedDomainEvent;
import microarch.delivery.core.domain.model.order.events.OrderCompletedDomainEvent;

import java.util.UUID;

public class Order extends Aggregate<UUID> {

    @Getter
    private final Location location;
    @Getter
    private final Volume volume;
    @Getter
    private OrderStatus status;

    public static Result<Order, Error> create(UUID id, Location location, Volume volume) {
        return restore(id, location, volume, OrderStatus.CREATED);
    }

    public static Result<Order, Error> restore(UUID id, Location location, Volume volume, OrderStatus status) {
        var err = Guard.againstNullOrEmpty(id, "id");
        if (err != null) {
            return Result.failure(err);
        }
        if (location == null) {
            return Result.failure(GeneralErrors.valueIsRequired("location"));
        }
        if (volume == null) {
            return Result.failure(GeneralErrors.valueIsRequired("volume"));
        }
        if (volume.getValue() <= 0) {
            return Result.failure(GeneralErrors.valueMustBeGreaterThan("volume", volume.getValue(), 0));
        }
        if (status == null) {
            return Result.failure(GeneralErrors.valueIsRequired("status"));
        }
        return Result.success(new Order(id, location, volume, status));
    }

    private Order(UUID id, Location location, Volume volume, OrderStatus status) {
        super(id);
        this.location = location;
        this.volume = volume;
        this.status = status;
    }

    public UnitResult<Error> assignOrder() {
        return switch (status) {
            case CREATED -> {
                status = OrderStatus.ASSIGNED;
                raiseDomainEvent(new OrderAssignedDomainEvent(this));
                yield UnitResult.success();
            }
            case ASSIGNED -> UnitResult.failure(Errors.orderAlreadyAssigned());
            case COMPLETED -> UnitResult.failure(Errors.orderAlreadyCompleted());
        };
    }

    public UnitResult<Error> completeOrder() {
        return switch (status) {
            case ASSIGNED -> {
                status = OrderStatus.COMPLETED;
                raiseDomainEvent(new OrderCompletedDomainEvent(this));
                yield UnitResult.success();
            }
            case CREATED -> UnitResult.failure(Errors.orderShouldBeAssigned());
            case COMPLETED -> UnitResult.failure(Errors.orderAlreadyCompleted());
        };
    }

    public static class Errors {
        public static Error orderAlreadyAssigned() {
            return Error.of(
                    "order.status.is.already.assigned",
                    "Заказ уже в статусе ASSIGNED"
            );
        }

        public static Error orderAlreadyCompleted() {
            return Error.of(
                    "order.status.is.already.completed",
                    "Заказ уже в статусе COMPLETED"
            );
        }

        public static Error orderShouldBeAssigned() {
            return Error.of(
                    "order.should.be.assigned",
                    "Заказ должен быть в статусе ASSIGNED"
            );
        }
    }
}
