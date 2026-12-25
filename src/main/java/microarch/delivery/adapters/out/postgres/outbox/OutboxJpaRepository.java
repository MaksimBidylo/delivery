package microarch.delivery.adapters.out.postgres.outbox;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.UUID;

public interface OutboxJpaRepository extends JpaRepository<OutboxMessage, UUID> {

    @Query("select m from OutboxMessage m where m.processedOnUtc is null order by m.occurredOnUtc, m.id")
    List<OutboxMessage> findUnprocessedMessages();
}
