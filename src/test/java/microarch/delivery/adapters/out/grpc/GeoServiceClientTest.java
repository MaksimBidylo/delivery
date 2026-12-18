package microarch.delivery.adapters.out.grpc;

import clients.geo.GeoGrpc;
import clients.geo.GeoProto;
import clients.geo.GeoProto.GetGeolocationReply;
import clients.geo.GeoProto.GetGeolocationRequest;
import io.grpc.Server;
import io.grpc.Status;
import io.grpc.netty.shaded.io.grpc.netty.NettyServerBuilder;
import io.grpc.stub.StreamObserver;
import libs.errs.DomainInvariantException;
import microarch.delivery.ApplicationProperties;
import microarch.delivery.core.domain.model.kernel.Address;
import microarch.delivery.core.domain.model.kernel.Location;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class GeoServiceClientTest {

    private Server server;
    private GeoServiceClient client;

    @BeforeEach
    void start() throws IOException {
        server = NettyServerBuilder.forAddress(new InetSocketAddress("127.0.0.1", 0))
                .addService(new GeoGrpc.GeoImplBase() {
                    @Override
                    public void getGeolocation(GetGeolocationRequest request, StreamObserver<GetGeolocationReply> reply) {
                        switch (request.getStreet()) {
                            case "Тверская" -> reply.onNext(GetGeolocationReply.newBuilder()
                                    .setLocation(GeoProto.Location.newBuilder().setX(7).setY(2)).build());
                            case "Без координат" -> reply.onNext(GetGeolocationReply.getDefaultInstance());
                            case "Вне карты" -> reply.onNext(GetGeolocationReply.newBuilder()
                                    .setLocation(GeoProto.Location.newBuilder().setX(11).setY(2)).build());
                            case "Неизвестная" -> {
                                reply.onError(Status.NOT_FOUND.asRuntimeException());
                                return;
                            }
                            default -> {
                                reply.onError(Status.UNAVAILABLE.asRuntimeException());
                                return;
                            }
                        }
                        reply.onCompleted();
                    }
                }).build().start();
        var properties = new ApplicationProperties();
        var geo = properties.getGrpc().getGeoService();
        geo.setHost("127.0.0.1");
        geo.setPort(server.getPort());
        client = new GeoServiceClient(properties);
    }

    @AfterEach
    void stop() {
        client.close();
        server.shutdownNow();
    }

    @Test
    void sendsStreetAndMapsCoordinates() {
        assertEquals(Optional.of(Location.mustCreate(7, 2)), client.getLocation(address("Тверская")));
    }

    @Test
    void returnsEmptyForUnknownStreet() {
        assertEquals(Optional.empty(), client.getLocation(address("Неизвестная")));
    }

    @Test
    void failsWhenGeoIsUnavailable() {
        assertThrows(IllegalStateException.class, () -> client.getLocation(address("Сбой")));
    }

    @Test
    void rejectsInvalidReplies() {
        assertThrows(IllegalStateException.class, () -> client.getLocation(address("Без координат")));
        assertThrows(DomainInvariantException.class, () -> client.getLocation(address("Вне карты")));
    }

    private static Address address(String street) {
        return Address.create("Россия", "Москва", street, "10", "42").getValueOrThrow();
    }
}
