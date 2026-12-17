package microarch.delivery.core.application.query;

import libs.errs.Error;
import libs.errs.Result;
import microarch.delivery.core.application.query.dto.CourierDto;

import java.util.List;

public interface GetAllCouriersQueryHandler {

    Result<List<CourierDto>, Error> handle(GetAllCouriersQuery query);
}
