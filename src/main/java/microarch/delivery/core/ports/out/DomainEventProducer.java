package microarch.delivery.core.ports.out;

import libs.ddd.DomainEvent;

public interface DomainEventProducer {

    void produce(DomainEvent event);
}
