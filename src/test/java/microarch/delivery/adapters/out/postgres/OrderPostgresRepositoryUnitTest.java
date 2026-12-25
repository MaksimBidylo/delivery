package microarch.delivery.adapters.out.postgres;

import microarch.delivery.adapters.out.postgres.model.OrderModel;
import microarch.delivery.core.domain.model.kernel.Location;
import microarch.delivery.core.domain.model.kernel.Volume;
import microarch.delivery.core.domain.model.order.Order;
import microarch.delivery.core.domain.model.order.OrderStatus;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class OrderPostgresRepositoryUnitTest {

    @Test
    void testFindAllNotCompleted() {
        var jpaRepository = mock(OrderJpaRepository.class);
        var repository = new OrderPostgresRepository(jpaRepository);
        var created = createOrder(2, 5);
        var assigned = createOrder(7, 3);
        assigned.assignOrder().getOrElseThrow();
        assigned.clearDomainEvents();
        when(jpaRepository.findAllByStatusIn(List.of(OrderStatus.CREATED, OrderStatus.ASSIGNED)))
                .thenReturn(List.of(OrderModel.fromDomain(created), OrderModel.fromDomain(assigned)));

        var orders = repository.findAllNotCompleted();

        assertThat(orders).usingRecursiveComparison().isEqualTo(List.of(created, assigned));
    }

    private static Order createOrder(int x, int y) {
        return Order.create(UUID.randomUUID(), Location.mustCreate(x, y), Volume.create(5).getValueOrThrow())
                .getValueOrThrow();
    }
}
