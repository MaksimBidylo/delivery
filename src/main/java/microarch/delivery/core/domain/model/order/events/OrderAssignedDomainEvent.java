package microarch.delivery.core.domain.model.order.events;

import libs.ddd.DomainEvent;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import microarch.delivery.core.domain.model.order.Order;

import java.util.UUID;

@Getter
@NoArgsConstructor(force = true, access = AccessLevel.PROTECTED)
public final class OrderAssignedDomainEvent extends DomainEvent {

    private final UUID orderId;

    public OrderAssignedDomainEvent(Order order) {
        super(order.getId());
        this.orderId = order.getId();
    }
}
