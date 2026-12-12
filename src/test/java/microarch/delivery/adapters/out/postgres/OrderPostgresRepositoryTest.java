package microarch.delivery.adapters.out.postgres;

import jakarta.persistence.EntityNotFoundException;
import microarch.delivery.PostgresTestBase;
import microarch.delivery.core.domain.model.kernel.Location;
import microarch.delivery.core.domain.model.kernel.Volume;
import microarch.delivery.core.domain.model.order.Order;
import microarch.delivery.core.domain.model.order.OrderStatus;
import microarch.delivery.core.ports.out.OrderRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DataJpaTest(showSql = false, properties = "spring.jpa.hibernate.ddl-auto=create-drop")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(OrderPostgresRepository.class)
class OrderPostgresRepositoryTest extends PostgresTestBase {

    @Autowired
    private OrderRepository repository;

    @Autowired
    private OrderJpaRepository jpaRepository;

    @Autowired
    private TestEntityManager entityManager;

    @ParameterizedTest(name = "{0}")
    @MethodSource("addCases")
    void testAdd(String description, Order order) {
        repository.add(order);
        flushAndClear();

        var restored = repository.findById(order.getId()).orElseThrow();
        assertOrdersEqual(order, restored);
    }

    private static Stream<Arguments> addCases() {
        return Stream.of(
                Arguments.of(
                        "Сохранение и восстановление нового заказа со всеми полями",
                        createOrder(OrderStatus.CREATED, 2, 7, 1)
                ),
                Arguments.of(
                        "Сохранение и восстановление назначенного заказа на границе карты",
                        createOrder(OrderStatus.ASSIGNED, 1, 10, 20)
                ),
                Arguments.of(
                        "Сохранение и восстановление завершённого заказа с максимальным объёмом",
                        createOrder(OrderStatus.COMPLETED, 10, 1, Integer.MAX_VALUE)
                )
        );
    }

    @Test
    void testAddWithSameId() {
        var order = createOrder(OrderStatus.CREATED, 3, 8, 5);
        repository.add(order);
        flushAndClear();
        order.assignOrder().getOrElseThrow();

        repository.add(order);
        flushAndClear();

        var restored = repository.findById(order.getId()).orElseThrow();

        assertEquals(1, jpaRepository.count());
        assertOrdersEqual(order, restored);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("updateCases")
    void testUpdate(String description, Order order) {
        repository.add(order);
        flushAndClear();

        if (order.getStatus() == OrderStatus.CREATED) {
            order.assignOrder().getOrElseThrow();
        } else {
            order.completeOrder().getOrElseThrow();
        }

        repository.update(order);
        flushAndClear();

        var restored = repository.findById(order.getId()).orElseThrow();

        assertEquals(1, jpaRepository.count());
        assertOrdersEqual(order, restored);
    }

    private static Stream<Arguments> updateCases() {
        return Stream.of(
                Arguments.of(
                        "Сохранение назначения заказа при обновлении",
                        createOrder(OrderStatus.CREATED, 1, 10, 20)
                ),
                Arguments.of(
                        "Сохранение завершения заказа при обновлении",
                        createOrder(OrderStatus.ASSIGNED, 10, 1, Integer.MAX_VALUE)
                )
        );
    }

    @Test
    void testUpdateMissingOrder() {
        var order = createOrder(OrderStatus.CREATED, 3, 8, 5);

        var error = assertThrows(EntityNotFoundException.class, () -> repository.update(order));

        assertEquals("Order not found: " + order.getId(), error.getMessage());
        assertEquals(0, jpaRepository.count());
    }

    @Test
    void testFindMissingOrder() {
        var result = repository.findById(UUID.randomUUID());

        assertTrue(result.isEmpty());
    }

    @Test
    void testFindAnyCreated() {
        var first = createOrder(OrderStatus.CREATED, 2, 7, 1);
        var second = createOrder(OrderStatus.CREATED, 8, 3, 20);
        store(List.of(first, second, createOrder(OrderStatus.ASSIGNED), createOrder(OrderStatus.COMPLETED)));

        var restored = repository.findAnyCreated().orElseThrow();
        var expected = restored.getId().equals(first.getId()) ? first : second;

        assertOrdersEqual(expected, restored);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("withoutCreatedCases")
    void testNoCreated(String description, List<Order> orders) {
        store(orders);

        var result = repository.findAnyCreated();

        assertTrue(result.isEmpty());
    }

    private static Stream<Arguments> withoutCreatedCases() {
        return Stream.of(
                Arguments.of(
                        "В пустой БД нет нового заказа",
                        List.of()
                ),
                Arguments.of(
                        "Назначенные и завершённые заказы не считаются новыми",
                        List.of(createOrder(OrderStatus.ASSIGNED), createOrder(OrderStatus.COMPLETED))
                )
        );
    }

    @Test
    void testFindAllAssigned() {
        var first = createOrder(OrderStatus.ASSIGNED, 2, 7, 1);
        var second = createOrder(OrderStatus.ASSIGNED, 8, 3, 20);
        store(List.of(first, second, createOrder(OrderStatus.CREATED), createOrder(OrderStatus.COMPLETED)));

        var restored = repository.findAllAssigned();
        var byId = restored.stream().collect(Collectors.toMap(Order::getId, order -> order));

        assertEquals(2, restored.size());
        assertOrdersEqual(first, byId.get(first.getId()));
        assertOrdersEqual(second, byId.get(second.getId()));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("withoutAssignedCases")
    void testNoAssigned(String description, List<Order> orders) {
        store(orders);

        var result = repository.findAllAssigned();

        assertTrue(result.isEmpty());
    }

    private static Stream<Arguments> withoutAssignedCases() {
        return Stream.of(
                Arguments.of(
                        "В пустой БД нет назначенных заказов",
                        List.of()
                ),
                Arguments.of(
                        "Новые и завершённые заказы не входят в назначенные",
                        List.of(createOrder(OrderStatus.CREATED), createOrder(OrderStatus.COMPLETED))
                )
        );
    }

    private void store(List<Order> orders) {
        orders.forEach(repository::add);
        flushAndClear();
    }

    private void flushAndClear() {
        entityManager.flush();
        entityManager.clear();
    }

    private static Order createOrder(OrderStatus status, int x, int y, int volume) {
        var order = Order.create(UUID.randomUUID(), Location.mustCreate(x, y), Volume.create(volume).getValueOrThrow())
                .getValueOrThrow();
        if (status != OrderStatus.CREATED) {
            order.assignOrder().getOrElseThrow();
        }
        if (status == OrderStatus.COMPLETED) {
            order.completeOrder().getOrElseThrow();
        }
        return order;
    }

    private static Order createOrder(OrderStatus status) {
        return createOrder(status, 3, 8, 5);
    }

    private static void assertOrdersEqual(Order expected, Order actual) {
        assertNotNull(actual);
        assertEquals(expected.getId(), actual.getId());
        assertEquals(expected.getLocation(), actual.getLocation());
        assertEquals(expected.getVolume(), actual.getVolume());
        assertEquals(expected.getStatus(), actual.getStatus());
    }
}
