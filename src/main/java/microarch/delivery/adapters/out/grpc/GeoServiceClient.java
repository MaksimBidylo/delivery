package microarch.delivery.adapters.out.grpc;

import clients.geo.GeoGrpc;
import clients.geo.GeoProto.GetGeolocationRequest;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import jakarta.annotation.PreDestroy;
import microarch.delivery.ApplicationProperties;
import microarch.delivery.core.domain.model.kernel.Address;
import microarch.delivery.core.domain.model.kernel.Location;
import microarch.delivery.core.ports.out.GeoService;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.concurrent.TimeUnit;

@Component
public class GeoServiceClient implements GeoService {

    private final ManagedChannel channel;
    private final GeoGrpc.GeoBlockingStub client;

    public GeoServiceClient(ApplicationProperties properties) {
        var geo = properties.getGrpc().getGeoService();
        channel = ManagedChannelBuilder.forAddress(geo.getHost(), geo.getPort()).usePlaintext().build();
        client = GeoGrpc.newBlockingStub(channel);
    }

    @Override
    public Optional<Location> getLocation(Address address) {
        var request = GetGeolocationRequest.newBuilder().setStreet(address.getStreet()).build();
        try {
            var reply = client.withDeadlineAfter(3, TimeUnit.SECONDS).getGeolocation(request);
            if (!reply.hasLocation()) {
                throw new IllegalStateException("Geo не вернул координаты");
            }
            var point = reply.getLocation();
            return Optional.of(Location.mustCreate(point.getX(), point.getY()));
        } catch (StatusRuntimeException ex) {
            var code = ex.getStatus().getCode();
            if (code == Status.Code.NOT_FOUND || code == Status.Code.INVALID_ARGUMENT) {
                return Optional.empty();
            }
            throw new IllegalStateException("Ошибка запроса к Geo", ex);
        }
    }

    @PreDestroy
    void close() {
        channel.shutdownNow();
    }
}
