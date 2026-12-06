package microarch.delivery.adapters.out.postgres.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import microarch.delivery.core.domain.model.kernel.Location;
import microarch.delivery.core.domain.model.kernel.Volume;
import microarch.delivery.core.domain.model.order.Order;
import microarch.delivery.core.domain.model.order.OrderStatus;

import java.util.UUID;

@Entity
@Table(name = "orders")
@Getter
@AllArgsConstructor
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class OrderModel {

    @Id
    private UUID id;

    @Column(name = "horizontal_coordinate", nullable = false)
    private int horizontalCoordinate;

    @Column(name = "vertical_coordinate", nullable = false)
    private int verticalCoordinate;

    @Column(nullable = false)
    private int volume;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private OrderStatus status;

    public static OrderModel fromDomain(Order order) {
        return new OrderModel(
                order.getId(),
                order.getLocation().getHorizontalCoordinate(),
                order.getLocation().getVerticalCoordinate(),
                order.getVolume().getValue(),
                order.getStatus()
        );
    }

    public Order toDomain() {
        return Order.restore(
                id,
                Location.mustCreate(horizontalCoordinate, verticalCoordinate),
                Volume.create(volume).getValueOrThrow(),
                status
        ).getValueOrThrow();
    }
}
