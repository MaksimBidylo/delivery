package microarch.delivery.adapters.out.postgres.model;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import microarch.delivery.core.domain.model.courier.Assignment;
import microarch.delivery.core.domain.model.courier.Courier;
import microarch.delivery.core.domain.model.kernel.Location;
import microarch.delivery.core.domain.model.kernel.Volume;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Entity
@Table(name = "couriers")
@Getter
@AllArgsConstructor
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CourierModel {

    @Id
    private UUID id;

    @JdbcTypeCode(SqlTypes.LONG32VARCHAR)
    @Column(nullable = false)
    private String name;

    @Column(name = "horizontal_coordinate", nullable = false)
    private int horizontalCoordinate;

    @Column(name = "vertical_coordinate", nullable = false)
    private int verticalCoordinate;

    @Column(nullable = false)
    private int volume;

    @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true)
    @JoinColumn(name = "courier_id", nullable = false)
    private List<AssignmentModel> assignments = new ArrayList<>();

    public static CourierModel fromDomain(Courier courier) {
        var assignments = courier.getAssignments().values().stream()
                .map(AssignmentModel::fromDomain)
                .collect(Collectors.toCollection(ArrayList::new));

        return new CourierModel(
                courier.getId(),
                courier.getName(),
                courier.getLocation().getHorizontalCoordinate(),
                courier.getLocation().getVerticalCoordinate(),
                courier.getVolume().getValue(),
                assignments
        );
    }

    public Courier toDomain() {
        var restoredAssignments = assignments.stream()
                .map(AssignmentModel::toDomain)
                .map(Assignment::toSnapshot)
                .toList();

        return Courier.restore(
                id,
                name,
                Location.mustCreate(horizontalCoordinate, verticalCoordinate),
                Volume.create(volume).getValueOrThrow(),
                restoredAssignments
        ).getValueOrThrow();
    }
}
