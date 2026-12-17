package microarch.delivery.adapters.out.postgres;

import microarch.delivery.adapters.out.postgres.model.OrderModel;
import microarch.delivery.core.domain.model.order.OrderStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OrderJpaRepository extends JpaRepository<OrderModel, UUID> {

    Optional<OrderModel> findFirstByStatus(OrderStatus status);

    List<OrderModel> findAllByStatus(OrderStatus status);

    List<OrderModel> findAllByStatusIn(List<OrderStatus> statuses);
}
