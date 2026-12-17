package microarch.delivery.core.ports.out;

import microarch.delivery.core.domain.model.order.Order;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OrderRepository {

    void add(Order order);

    void update(Order order);

    Optional<Order> findById(UUID id);

    Optional<Order> findAnyCreated();

    List<Order> findAllAssigned();

    List<Order> findAllNotCompleted();
}
