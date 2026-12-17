package microarch.delivery.adapters.in.job;

import libs.errs.UnitResult;
import microarch.delivery.core.application.command.AssignOrderCommand;
import microarch.delivery.core.application.command.AssignOrderCommandHandler;
import microarch.delivery.core.domain.services.OrderDispatcher;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.scheduling.annotation.EnableScheduling;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AssignOrderJobTest {

    @EnableScheduling
    static class SchedulingConfig {
    }

    @Test
    void retriesAssignmentAfterNoCourierWasAvailable() {
        var handler = mock(AssignOrderCommandHandler.class);
        when(handler.handle(any())).thenReturn(UnitResult.failure(OrderDispatcher.Errors.noSuitableCourier()))
                .thenReturn(UnitResult.success());

        try (var context = new AnnotationConfigApplicationContext()) {
            context.registerBean(AssignOrderCommandHandler.class, () -> handler);
            context.register(SchedulingConfig.class, AssignOrderJob.class);
            context.refresh();

            verify(handler, timeout(3000).atLeast(2)).handle(any(AssignOrderCommand.class));
        }
    }
}
