package microarch.delivery.core.application.query.dto;

import microarch.delivery.core.domain.model.kernel.Location;

import java.util.UUID;

public record OrderDto(UUID id, Location location) {
}
