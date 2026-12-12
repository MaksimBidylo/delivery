package microarch.delivery.core.application.query;

import libs.errs.Error;
import libs.errs.GeneralErrors;
import libs.errs.Result;
import lombok.RequiredArgsConstructor;
import microarch.delivery.core.application.query.dto.CourierDto;
import microarch.delivery.core.ports.out.CourierRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class GetAllCouriersQueryHandlerImpl implements GetAllCouriersQueryHandler {

    private final CourierRepository courierRepository;

    @Override
    @Transactional(readOnly = true)
    public Result<List<CourierDto>, Error> handle(GetAllCouriersQuery query) {
        if (query == null) {
            return Result.failure(GeneralErrors.valueIsRequired("query"));
        }

        var couriers = courierRepository.findAll().stream()
                .map(courier -> new CourierDto(courier.getId(), courier.getName(), courier.getLocation()))
                .toList();
        return Result.success(couriers);
    }
}
