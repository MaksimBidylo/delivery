package microarch.delivery.adapters.out.postgres;

import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import microarch.delivery.adapters.out.postgres.model.CourierModel;
import microarch.delivery.core.domain.model.courier.Courier;
import microarch.delivery.core.ports.out.CourierRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class CourierPostgresRepository implements CourierRepository {

    private final CourierJpaRepository courierJpaRepository;

    @Override
    public void add(Courier courier) {
        Objects.requireNonNull(courier, "courier");
        courierJpaRepository.save(CourierModel.fromDomain(courier));
    }

    @Override
    public void update(Courier courier) {
        Objects.requireNonNull(courier, "courier");
        courierJpaRepository.findById(courier.getId())
                .orElseThrow(() -> new EntityNotFoundException("Courier not found: " + courier.getId()));
        courierJpaRepository.save(CourierModel.fromDomain(courier));
    }

    @Override
    public Optional<Courier> findById(UUID id) {
        return courierJpaRepository.findById(id)
                .map(CourierModel::toDomain);
    }

    @Override
    public List<Courier> findAll() {
        return courierJpaRepository.findAll().stream()
                .map(CourierModel::toDomain)
                .toList();
    }
}
