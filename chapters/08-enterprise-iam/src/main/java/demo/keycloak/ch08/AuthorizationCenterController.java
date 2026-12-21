package demo.keycloak.ch08;

import org.springframework.context.annotation.Profile;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Profile("center")
class AuthorizationCenterController {
    private final AuthorizationCenter service;

    AuthorizationCenterController(AuthorizationCenter service) {
        this.service = service;
    }

    @GetMapping("/internal/context")
    Decision context(
            @AuthenticationPrincipal Jwt token, @RequestParam(required = false) Integer tenantId) {
        return service.context(token, tenantId);
    }
}
