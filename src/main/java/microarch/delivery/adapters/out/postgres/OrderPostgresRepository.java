package microarch.delivery.adapters.out.postgres;

import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import microarch.delivery.adapters.out.postgres.model.OrderModel;
import microarch.delivery.core.domain.model.order.Order;
import microarch.delivery.core.domain.model.order.OrderStatus;
import microarch.delivery.core.ports.out.OrderRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class OrderPostgresRepository implements OrderRepository {

    private final OrderJpaRepository orderJpaRepository;

    @Override
    public void add(Order order) {
        Objects.requireNonNull(order, "order");
        orderJpaRepository.save(OrderModel.fromDomain(order));
    }

    @Override
    public void update(Order order) {
        Objects.requireNonNull(order, "order");
        orderJpaRepository.findById(order.getId())
                .orElseThrow(() -> new EntityNotFoundException("Order not found: " + order.getId()));
        orderJpaRepository.save(OrderModel.fromDomain(order));
    }

    @Override
    public Optional<Order> findById(UUID id) {
        return orderJpaRepository.findById(id)
                .map(OrderModel::toDomain);
    }

    @Override
    public Optional<Order> findAnyCreated() {
        return orderJpaRepository.findFirstByStatus(OrderStatus.CREATED)
                .map(OrderModel::toDomain);
    }

    @Override
    public List<Order> findAllAssigned() {
        return orderJpaRepository.findAllByStatus(OrderStatus.ASSIGNED).stream()
                .map(OrderModel::toDomain)
                .toList();
    }

    @Override
    public List<Order> findAllNotCompleted() {
        return orderJpaRepository.findAllByStatusIn(List.of(OrderStatus.CREATED, OrderStatus.ASSIGNED)).stream()
                .map(OrderModel::toDomain)
                .toList();
    }
}
