package microarch.delivery;

import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import microarch.delivery.adapters.in.http.model.Error;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Error> handleFailure(ResponseStatusException ex) {
        var status = ex.getStatusCode();
        return ResponseEntity.status(status).body(new Error(status.value(), ex.getReason()));
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class,
            ConstraintViolationException.class})
    public ResponseEntity<Error> handleInvalidRequest() {
        return ResponseEntity.badRequest().body(new Error(400, "Некорректные параметры запроса"));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Error> handleUnexpected(Exception ex) {
        if (ex instanceof ErrorResponse error && error.getStatusCode().is4xxClientError()) {
            var status = error.getStatusCode();
            return ResponseEntity.status(status).body(new Error(status.value(), "Некорректные параметры запроса"));
        }
        log.error("Ошибка при обработке HTTP-запроса", ex);
        return ResponseEntity.internalServerError().body(new Error(500, "Внутренняя ошибка сервиса"));
    }
}
