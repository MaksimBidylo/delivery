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
import microarch.delivery.core.domain.model.courier.Assignment;
import microarch.delivery.core.domain.model.courier.Assignment.AssignmentSnapshot;
import microarch.delivery.core.domain.model.courier.AssignmentStatus;
import microarch.delivery.core.domain.model.kernel.Location;
import microarch.delivery.core.domain.model.kernel.Volume;

import java.util.UUID;

@Entity
@Table(name = "assignments")
@Getter
@AllArgsConstructor
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AssignmentModel {

    @Id
    private UUID id;

    @Column(name = "order_id", nullable = false)
    private UUID orderId;

    @Column(nullable = false)
    private int volume;

    @Column(name = "horizontal_coordinate", nullable = false)
    private int horizontalCoordinate;

    @Column(name = "vertical_coordinate", nullable = false)
    private int verticalCoordinate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AssignmentStatus status;

    public static AssignmentModel fromDomain(AssignmentSnapshot assignment) {
        return new AssignmentModel(
                assignment.id(),
                assignment.orderId(),
                assignment.volume().getValue(),
                assignment.location().getHorizontalCoordinate(),
                assignment.location().getVerticalCoordinate(),
                assignment.status()
        );
    }

    public Assignment toDomain() {
        return Assignment.restore(
                id,
                orderId,
                Volume.create(volume).getValueOrThrow(),
                Location.mustCreate(horizontalCoordinate, verticalCoordinate),
                status
        ).getValueOrThrow();
    }
}
