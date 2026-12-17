package microarch.delivery.adapters.in.http;

import libs.errs.GeneralErrors;
import libs.errs.Result;
import libs.errs.UnitResult;
import microarch.delivery.core.application.command.CompleteOrderCommandHandler;
import microarch.delivery.core.application.command.CreateCourierCommandHandler;
import microarch.delivery.core.application.command.CreateOrderCommandHandler;
import microarch.delivery.core.application.command.MoveCourierCommandHandler;
import microarch.delivery.core.application.query.GetAllCouriersQueryHandler;
import microarch.delivery.core.application.query.GetNotCompletedOrdersQueryHandler;
import microarch.delivery.core.application.query.dto.CourierDto;
import microarch.delivery.core.application.query.dto.LocationDto;
import microarch.delivery.core.application.query.dto.OrderDto;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest({OrderController.class, CourierController.class})
class DeliveryHttpTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private CreateOrderCommandHandler createOrder;
    @MockitoBean
    private CompleteOrderCommandHandler completeOrder;
    @MockitoBean
    private GetNotCompletedOrdersQueryHandler getOrders;
    @MockitoBean
    private CreateCourierCommandHandler createCourier;
    @MockitoBean
    private MoveCourierCommandHandler moveCourier;
    @MockitoBean
    private GetAllCouriersQueryHandler getCouriers;

    private final UUID orderId = UUID.randomUUID();
    private final UUID courierId = UUID.randomUUID();
    private final String orderBody = """
            {"id":"%s","volume":5,"address":{"country":"Россия","city":"Москва",
             "street":"Тверская","house":"10","apartment":"42"}}
            """.formatted(orderId);

    @Test
    void createsOrderWithAddressAndVolume() throws Exception {
        when(createOrder.handle(argThat(command -> orderId.equals(command.getOrderId())
                && command.getVolume().getValue() == 5
                && command.getAddress().getCountry().equals("Россия")
                && command.getAddress().getCity().equals("Москва")
                && command.getAddress().getStreet().equals("Тверская")
                && command.getAddress().getHouse().equals("10")
                && command.getAddress().getApartment().equals("42")))).thenReturn(UnitResult.success());

        mvc.perform(post("/api/v1/orders").contentType(APPLICATION_JSON).content(orderBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.orderId").value(orderId.toString()));
    }

    @Test
    void rejectsUnknownAddress() throws Exception {
        var error = CreateOrderCommandHandler.Errors.addressNotFound();
        when(createOrder.handle(any())).thenReturn(UnitResult.failure(error));

        mvc.perform(post("/api/v1/orders").contentType(APPLICATION_JSON).content(orderBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400));
    }

    @Test
    void reportsDuplicateOrderAsConflict() throws Exception {
        var error = CreateOrderCommandHandler.Errors.orderAlreadyExists(orderId);
        when(createOrder.handle(any())).thenReturn(UnitResult.failure(error));

        mvc.perform(post("/api/v1/orders").contentType(APPLICATION_JSON).content(orderBody))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(409));
    }

    @Test
    void hidesGeoFailureDetails() throws Exception {
        when(createOrder.handle(any())).thenThrow(new IllegalStateException("Geo unavailable"));

        mvc.perform(post("/api/v1/orders").contentType(APPLICATION_JSON).content(orderBody))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value(500))
                .andExpect(jsonPath("$.message").value("Внутренняя ошибка сервиса"));
    }

    @Test
    void rejectsStringVolumeBeforeCallingHandler() throws Exception {
        mvc.perform(post("/api/v1/orders").contentType(APPLICATION_JSON).content("""
                {"id":"%s","volume":"5","address":{"country":"Россия","city":"Москва",
                 "street":"Тверская","house":"10","apartment":"42"}}
                """.formatted(orderId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400));
        verifyNoInteractions(createOrder);
    }

    @Test
    void createsCourierAndReturnsGeneratedId() throws Exception {
        when(createCourier.handle(argThat(command -> command.getName().equals("Анна"))))
                .thenReturn(Result.success(courierId));

        mvc.perform(post("/api/v1/couriers").contentType(APPLICATION_JSON).content("""
                {"name":"Анна"}
                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.courierId").value(courierId.toString()));
    }

    @Test
    void movesCourier() throws Exception {
        when(moveCourier.handle(argThat(command -> courierId.equals(command.getCourierId())
                && command.getLocation().getHorizontalCoordinate() == 3
                && command.getLocation().getVerticalCoordinate() == 7))).thenReturn(UnitResult.success());

        mvc.perform(post("/api/v1/couriers/{id}/move", courierId)
                        .contentType(APPLICATION_JSON).content("{\"x\":3,\"y\":7}"))
                .andExpect(status().isOk())
                .andExpect(content().string(""));
    }

    @Test
    void completesOrder() throws Exception {
        when(completeOrder.handle(argThat(command -> courierId.equals(command.getCourierId())
                && orderId.equals(command.getOrderId())))).thenReturn(UnitResult.success());

        mvc.perform(post("/api/v1/couriers/{courierId}/orders/{orderId}/complete", courierId, orderId))
                .andExpect(status().isOk())
                .andExpect(content().string(""));
    }

    @Test
    void listsActiveOrders() throws Exception {
        when(getOrders.handle(any())).thenReturn(Result.success(List.of(new OrderDto(orderId, new LocationDto(3, 7)))));

        mvc.perform(get("/api/v1/orders/active"))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        [{"id":"%s","location":{"x":3,"y":7}}]
                        """.formatted(orderId)));
    }

    @Test
    void listsCouriers() throws Exception {
        var courier = new CourierDto(courierId, "Анна", new LocationDto(2, 5));
        when(getCouriers.handle(any())).thenReturn(Result.success(List.of(courier)));

        mvc.perform(get("/api/v1/couriers"))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        [{"id":"%s","name":"Анна","location":{"x":2,"y":5}}]
                        """.formatted(courierId)));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{", "{\"x\":2}", "{\"x\":0,\"y\":5}", "{\"x\":1,\"y\":11}", "{\"x\":2.5,\"y\":3}",
            "{\"x\":\"2\",\"y\":3}", "{\"x\":2,\"y\":\"3\"}"
    })
    void rejectsInvalidMoveBeforeCallingHandler(String body) throws Exception {
        mvc.perform(post("/api/v1/couriers/{id}/move", courierId).contentType(APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.message").isNotEmpty());
        verifyNoInteractions(moveCourier);
    }

    @Test
    void rejectsInvalidPathId() throws Exception {
        mvc.perform(post("/api/v1/couriers/invalid/orders/{orderId}/complete", orderId))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400));
        verifyNoInteractions(completeOrder);
    }

    @Test
    void rejectsMissingAddress() throws Exception {
        mvc.perform(post("/api/v1/orders").contentType(APPLICATION_JSON).content("""
                {"id":"%s","volume":5}
                """.formatted(orderId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400));
        verifyNoInteractions(createOrder);
    }

    @Test
    void reportsMissingOrderAsConflict() throws Exception {
        var error = GeneralErrors.notFound("order", orderId);
        when(completeOrder.handle(any())).thenReturn(UnitResult.failure(error));

        mvc.perform(post("/api/v1/couriers/{courierId}/orders/{orderId}/complete", courierId, orderId))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(409))
                .andExpect(jsonPath("$.message").value(error.getMessage()));
    }

    @Test
    void hidesUnexpectedErrorDetails() throws Exception {
        when(getOrders.handle(any())).thenThrow(new IllegalStateException("database unavailable"));

        mvc.perform(get("/api/v1/orders/active"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value(500))
                .andExpect(jsonPath("$.message").value("Внутренняя ошибка сервиса"));
    }
}
