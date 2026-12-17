package microarch.delivery.core.application.query;

import libs.errs.Error;
import libs.errs.Result;
import microarch.delivery.core.application.query.dto.OrderDto;

import java.util.List;

public interface GetNotCompletedOrdersQueryHandler {

    Result<List<OrderDto>, Error> handle(GetNotCompletedOrdersQuery query);
}
