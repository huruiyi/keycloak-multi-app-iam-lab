package demo.keycloak.ch06;

import demo.keycloak.ch06.CenterClient.Decision;
import demo.keycloak.ch06.Permissions.Access;

import org.springframework.context.annotation.Profile;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Profile("center")
class DecisionController {
    private final Directory directory;
    private final Permissions permissions;

    DecisionController(Directory directory, Permissions permissions) {
        this.directory = directory;
        this.permissions = permissions;
    }

    @GetMapping("/internal/context")
    Decision context(
            @AuthenticationPrincipal Jwt token, @RequestParam(required = false) Long tenantId) {
        var context = directory.context(token.getSubject());
        var access =
                tenantId != null && context.tenant(tenantId) != null
                        ? permissions.access(
                                token.getSubject(), tenantId, token.getClaimAsString("azp"))
                        : Access.EMPTY;
        return new Decision(context, access);
    }
}
