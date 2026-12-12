package demo.keycloak.ch06;

import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.ModelAndView;

@ControllerAdvice
class RequestErrors {
    @ExceptionHandler(value = ResponseStatusException.class, produces = "text/html")
    ModelAndView html(ResponseStatusException error) {
        var view = new ModelAndView("request-error");
        view.setStatus(error.getStatusCode());
        view.addObject("status", error.getStatusCode().value());
        view.addObject("reason", error.getReason());
        return view;
    }

    @ExceptionHandler(value = ResponseStatusException.class, produces = "application/json")
    ResponseEntity<ProblemDetail> json(ResponseStatusException error) {
        return ResponseEntity.status(error.getStatusCode()).body(error.getBody());
    }
}
