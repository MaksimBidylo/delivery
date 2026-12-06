package microarch.delivery.adapters.out.postgres;

import microarch.delivery.adapters.out.postgres.model.CourierModel;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CourierJpaRepository extends JpaRepository<CourierModel, UUID> {

    @Override
    @EntityGraph(attributePaths = "assignments")
    Optional<CourierModel> findById(UUID id);

    @Override
    @EntityGraph(attributePaths = "assignments")
    List<CourierModel> findAll();
}
