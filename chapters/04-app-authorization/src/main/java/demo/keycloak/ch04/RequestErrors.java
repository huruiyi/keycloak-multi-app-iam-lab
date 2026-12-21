package demo.keycloak.ch04;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.ModelAndView;

@ControllerAdvice
class RequestErrors {
    static ResponseStatusException response(BusinessException error) {
        var status =
                switch (error.kind) {
                    case DENIED -> HttpStatus.FORBIDDEN;
                    case MISSING -> HttpStatus.NOT_FOUND;
                    case INVALID -> HttpStatus.BAD_REQUEST;
                };
        return new ResponseStatusException(status, error.getMessage(), error);
    }

    @ExceptionHandler(value = BusinessException.class, produces = "text/html")
    ModelAndView businessPage(BusinessException error, Authentication authentication) {
        return html(response(error), authentication);
    }

    @ExceptionHandler(value = BusinessException.class, produces = "application/json")
    ResponseEntity<ProblemDetail> businessJson(BusinessException error) {
        return json(response(error));
    }

    @ExceptionHandler(value = ResponseStatusException.class, produces = "text/html")
    ModelAndView html(ResponseStatusException error, Authentication authentication) {
        var view = new ModelAndView("request-error");
        view.setStatus(error.getStatusCode());
        view.addObject("status", error.getStatusCode().value());
        view.addObject("reason", publicReason(error));
        if (authentication != null && authentication.getPrincipal() instanceof OidcUser user) {
            view.addObject("username", user.getPreferredUsername());
        }
        return view;
    }

    @ExceptionHandler(value = ResponseStatusException.class, produces = "application/json")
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
