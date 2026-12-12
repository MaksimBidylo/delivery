package microarch.delivery.core.application.query;

import libs.errs.Error;
import libs.errs.GeneralErrors;
import libs.errs.Result;
import lombok.RequiredArgsConstructor;
import microarch.delivery.core.application.query.dto.OrderDto;
import microarch.delivery.core.ports.out.OrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class GetNotCompletedOrdersQueryHandlerImpl implements GetNotCompletedOrdersQueryHandler {

    private final OrderRepository orderRepository;

    @Override
    @Transactional(readOnly = true)
    public Result<List<OrderDto>, Error> handle(GetNotCompletedOrdersQuery query) {
        if (query == null) {
            return Result.failure(GeneralErrors.valueIsRequired("query"));
        }

        var orders = orderRepository.findAllNotCompleted().stream()
                .map(order -> new OrderDto(order.getId(), order.getLocation()))
                .toList();
        return Result.success(orders);
    }
}
