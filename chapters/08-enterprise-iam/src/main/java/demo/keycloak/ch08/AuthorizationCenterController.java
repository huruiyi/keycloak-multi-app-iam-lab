package demo.keycloak.ch08;

import java.util.*;
import jakarta.servlet.http.HttpSession;
import org.springframework.context.annotation.Profile;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import demo.keycloak.ch08.AuthorizationCenter.*;

@RestController
@Profile("center")
class AuthorizationCenterController {
    private final AuthorizationCenter service;

    AuthorizationCenterController(AuthorizationCenter service) {
        this.service = service;
    }

    @GetMapping("/internal/context")
    Decision context(@AuthenticationPrincipal Jwt token, @RequestParam(required=false) Integer tenantId) {
        return service.context(token, tenantId);
    }
}
