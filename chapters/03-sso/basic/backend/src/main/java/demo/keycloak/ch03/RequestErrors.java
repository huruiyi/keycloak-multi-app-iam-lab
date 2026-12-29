package demo.keycloak.ch03;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.server.ResponseStatusException;

@ControllerAdvice
class RequestErrors {
    static ResponseStatusException response(BusinessException error) {
        var status =
                switch (error.kind) {
                    case DENIED -> HttpStatus.FORBIDDEN;
                    case MISSING -> HttpStatus.NOT_FOUND;
                };
        return new ResponseStatusException(status, error.getMessage(), error);
    }

    @ExceptionHandler(BusinessException.class)
    ResponseEntity<ProblemDetail> businessJson(BusinessException error) {
        return json(response(error));
    }

    @ExceptionHandler(ResponseStatusException.class)
    ResponseEntity<ProblemDetail> json(ResponseStatusException error) {
        var body =
                error.getStatusCode().is5xxServerError()
                        ? ProblemDetail.forStatusAndDetail(
                                error.getStatusCode(), publicReason(error))
                        : error.getBody();
        return ResponseEntity.status(error.getStatusCode()).body(body);
    }

    private static String publicReason(ResponseStatusException error) {
        return error.getStatusCode().is5xxServerError() ? "服务暂时不可用，请稍后重试。" : error.getReason();
    }
}
