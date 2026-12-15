package microarch.delivery.core.application.query.dto;

import java.util.UUID;

public record OrderDto(UUID id, LocationDto location) {
}
