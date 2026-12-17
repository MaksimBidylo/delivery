package microarch.delivery.core.ports.out;

import microarch.delivery.core.domain.model.kernel.Address;
import microarch.delivery.core.domain.model.kernel.Location;

import java.util.Optional;

public interface GeoService {

    Optional<Location> getLocation(Address address);
}
