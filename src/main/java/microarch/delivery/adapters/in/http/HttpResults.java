package microarch.delivery.adapters.in.http;

import libs.errs.Error;
import libs.errs.Result;
import libs.errs.UnitResult;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

final class HttpResults {

    private HttpResults() {
    }

    static <T> T requireSuccess(Result<T, Error> result, HttpStatus failureStatus) {
        if (result.isFailure()) {
            throw new ResponseStatusException(failureStatus, result.getError().getMessage());
        }
        return result.getValue();
    }

    static void requireSuccess(UnitResult<Error> result, HttpStatus failureStatus) {
        result.getOrElseThrow(error -> new ResponseStatusException(failureStatus, error.getMessage()));
    }
}
