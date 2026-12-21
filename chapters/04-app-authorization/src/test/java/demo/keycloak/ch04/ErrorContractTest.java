package demo.keycloak.ch04;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class ErrorContractTest {
    @Test
    void keepsStatusWithoutDisclosingUpstreamDetails() {
        var failure = new ResponseStatusException(HttpStatus.BAD_GATEWAY, "internal-host:5432");
        var errors = new RequestErrors();
        var page = errors.html(failure, null);
        assertEquals(502, page.getStatus().value());
        assertFalse(page.getModel().toString().contains("internal-host"));
        var response = errors.json(failure);
        assertEquals(502, response.getStatusCode().value());
        assertFalse(response.getBody().toString().contains("internal-host"));
    }
}
