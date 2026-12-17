package microarch.delivery.adapters.in.job;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import microarch.delivery.core.application.command.AssignOrderCommand;
import microarch.delivery.core.application.command.AssignOrderCommandHandler;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class AssignOrderJob {

    private final AssignOrderCommandHandler handler;

    @Scheduled(fixedRate = 1000)
    public void assignOrder() {
        handler.handle(new AssignOrderCommand())
                .onFailure(error -> log.debug("Не удалось назначить заказ: {}", error.getMessage()));
    }
}
