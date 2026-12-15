package microarch.delivery.core.application.query.dto;

import java.util.UUID;

public record CourierDto(UUID id, String name, LocationDto location) {
}
