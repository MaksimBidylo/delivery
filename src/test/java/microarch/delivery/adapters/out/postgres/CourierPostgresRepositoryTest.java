package microarch.delivery.adapters.out.postgres;

import jakarta.persistence.EntityNotFoundException;
import microarch.delivery.PostgresTestBase;
import microarch.delivery.core.domain.model.courier.Courier;
import microarch.delivery.core.domain.model.kernel.Location;
import microarch.delivery.core.domain.model.kernel.Volume;
import microarch.delivery.core.domain.model.order.Order;
import microarch.delivery.core.ports.out.CourierRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DataJpaTest(showSql = false, properties = "spring.jpa.hibernate.ddl-auto=create-drop")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(CourierPostgresRepository.class)
class CourierPostgresRepositoryTest extends PostgresTestBase {

    @Autowired
    private CourierRepository repository;

    @Autowired
    private CourierJpaRepository jpaRepository;

    @Autowired
    private TestEntityManager entityManager;

    @ParameterizedTest(name = "{0}")
    @MethodSource("addCases")
    void testAdd(String description, Courier courier) {
        repository.add(courier);
        flushAndClear();

        var restored = repository.findById(courier.getId()).orElseThrow();

        assertCouriersEqual(courier, restored);
    }

    private static Stream<Arguments> addCases() {
        return Stream.of(
                Arguments.of(
                        "Сохранение имени курьера длиннее 255 символов",
                        createCourier("Я".repeat(256), 1, 1)
                ),
                Arguments.of(
                        "Сохранение и восстановление курьера без назначений с нулевой загрузкой",
                        createCourier("Курьер №1", 1, 10)
                ),
                Arguments.of(
                        "Сохранение и восстановление курьера с несколькими назначениями и загрузкой 20 литров",
                        fullCourier()
                ),
                Arguments.of(
                        "Сохранение завершённого назначения при нулевой текущей загрузке",
                        completedCourier()
                ),
                Arguments.of(
                        "Сохранение активных и завершённых назначений вместе с текущим местоположением",
                        mixedCourier()
                )
        );
    }

    @Test
    void testAddWithSameId() {
        var courier = fullCourier();
        repository.add(courier);
        flushAndClear();
        courier.move(Location.mustCreate(6, 5)).getOrElseThrow();

        repository.add(courier);
        flushAndClear();

        var restored = repository.findById(courier.getId()).orElseThrow();

        assertEquals(1, jpaRepository.count());
        assertCouriersEqual(courier, restored);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("updateCases")
    void testUpdate(String description, Courier courier, Consumer<Courier> change) {
        repository.add(courier);
        flushAndClear();
        change.accept(courier);

        repository.update(courier);
        flushAndClear();

        var restored = repository.findById(courier.getId()).orElseThrow();

        assertEquals(1, jpaRepository.count());
        assertCouriersEqual(courier, restored);
    }

    private static Stream<Arguments> updateCases() {
        var courierWithOrder = createCourier("Анна", 5, 5);
        var order = createOrder(7, 5, 6);
        courierWithOrder.assignOrder(order).getOrElseThrow();
        courierWithOrder.assignOrder(createOrder(5, 10, 1)).getOrElseThrow();

        Consumer<Courier> move = courier -> courier.move(Location.mustCreate(6, 5)).getOrElseThrow();
        Consumer<Courier> assign = courier -> courier.assignOrder(createOrder(2, 3, 9)).getOrElseThrow();
        Consumer<Courier> complete = courier -> courier.closeAssignment(order.getId()).getOrElseThrow();

        return Stream.of(
                Arguments.of(
                        "Обновление местоположения сохраняет назначения и загрузку",
                        fullCourier(),
                        move
                ),
                Arguments.of(
                        "Обновление добавляет назначение и сохраняет существующие назначения",
                        mixedCourier(),
                        assign
                ),
                Arguments.of(
                        "Обновление сохраняет завершение назначения и уменьшенную загрузку",
                        courierWithOrder,
                        complete
                )
        );
    }

    @Test
    void testUpdateMissingCourier() {
        var courier = fullCourier();

        var error = assertThrows(EntityNotFoundException.class, () -> repository.update(courier));

        assertEquals("Courier not found: " + courier.getId(), error.getMessage());
        assertEquals(0, jpaRepository.count());
    }

    @Test
    void testFindMissingCourier() {
        var result = repository.findById(UUID.randomUUID());

        assertTrue(result.isEmpty());
    }

    @Test
    void testFindAll() {
        var first = createCourier("Первый курьер", 10, 1);
        var second = mixedCourier();
        repository.add(first);
        repository.add(second);
        flushAndClear();

        var restored = repository.findAll();
        var byId = restored.stream().collect(Collectors.toMap(Courier::getId, courier -> courier));

        assertEquals(2, restored.size());
        assertCouriersEqual(first, byId.get(first.getId()));
        assertCouriersEqual(second, byId.get(second.getId()));
    }

    @Test
    void testNoCouriers() {
        var result = repository.findAll();

        assertTrue(result.isEmpty());
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void testRead() {
        var courier = mixedCourier();
        repository.add(courier);

        var restored = repository.findById(courier.getId()).orElseThrow();
        var all = repository.findAll();

        assertCouriersEqual(courier, restored);
        assertEquals(1, all.size());
        assertCouriersEqual(courier, all.getFirst());
    }

    private void flushAndClear() {
        entityManager.flush();
        entityManager.clear();
    }

    private static Courier createCourier(String name, int x, int y) {
        return Courier.create(name, Location.mustCreate(x, y)).getValueOrThrow();
    }

    private static Order createOrder(int volume, int x, int y) {
        return Order.create(UUID.randomUUID(), Location.mustCreate(x, y), Volume.create(volume).getValueOrThrow())
                .getValueOrThrow();
    }

    private static Courier fullCourier() {
        var courier = createCourier("Полностью загруженный курьер", 5, 5);
        courier.assignOrder(createOrder(7, 1, 10)).getOrElseThrow();
        courier.assignOrder(createOrder(13, 10, 1)).getOrElseThrow();
        return courier;
    }

    private static Courier completedCourier() {
        var courier = createCourier("Курьер с завершённым назначением", 3, 8);
        var order = createOrder(20, 3, 8);
        courier.assignOrder(order).getOrElseThrow();
        courier.closeAssignment(order.getId()).getOrElseThrow();
        return courier;
    }

    private static Courier mixedCourier() {
        var courier = createCourier("Курьер с историей назначений", 5, 5);
        var completedOrder = createOrder(7, 5, 5);
        courier.assignOrder(completedOrder).getOrElseThrow();
        courier.closeAssignment(completedOrder.getId()).getOrElseThrow();
        courier.assignOrder(createOrder(13, 1, 10)).getOrElseThrow();
        courier.assignOrder(createOrder(5, 10, 1)).getOrElseThrow();
        courier.move(Location.mustCreate(6, 5)).getOrElseThrow();
        return courier;
    }

    private static void assertCouriersEqual(Courier expected, Courier actual) {
        assertNotNull(actual);
        assertEquals(expected.getId(), actual.getId());
        assertEquals(expected.getName(), actual.getName());
        assertEquals(expected.getLocation(), actual.getLocation());
        assertEquals(expected.getVolume(), actual.getVolume());
        assertEquals(expected.getAssignments(), actual.getAssignments());
    }
}
