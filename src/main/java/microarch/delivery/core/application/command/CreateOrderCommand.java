package microarch.delivery.core.application.command;

import libs.errs.Error;
import libs.errs.GeneralErrors;
import libs.errs.Guard;
import libs.errs.Result;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.util.UUID;

@Getter
@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
public final class CreateOrderCommand {

    private final UUID orderId;
    private final String country;
    private final String city;
    private final String street;
    private final String house;
    private final String apartment;
    private final int volume;

    public static Result<CreateOrderCommand, Error> create(
            UUID orderId,
            String country,
            String city,
            String street,
            String house,
            String apartment,
            int volume
    ) {
        var err = Guard.againstNullOrEmpty(orderId, "orderId");
        if (err != null) {
            return Result.failure(err);
        }
        if (country == null) {
            return Result.failure(GeneralErrors.valueIsRequired("country"));
        }
        if (city == null) {
            return Result.failure(GeneralErrors.valueIsRequired("city"));
        }
        if (street == null) {
            return Result.failure(GeneralErrors.valueIsRequired("street"));
        }
        if (house == null) {
            return Result.failure(GeneralErrors.valueIsRequired("house"));
        }
        if (apartment == null) {
            return Result.failure(GeneralErrors.valueIsRequired("apartment"));
        }
        return Result.success(new CreateOrderCommand(orderId, country, city, street, house, apartment, volume));
    }
}
