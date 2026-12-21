package demo.keycloak.ch07;

import demo.keycloak.ch07.DemoApplication.Settings;

import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ResponseBody;

import java.util.List;
import java.util.Map;
import java.util.Objects;

@Controller
class AppController {
    private final Settings settings;
    private final BusinessStore business;

    AppController(Settings settings, BusinessStore business) {
        this.settings = settings;
        this.business = business;
    }

    @GetMapping("/")
    String home(Authentication authentication, Model model) {
        View view = view(authentication);
        model.addAttribute("title", settings.title());
        model.addAttribute("view", view);
        model.addAttribute("realm", settings.realm());
        model.addAttribute("appCode", settings.appCode());
        model.addAttribute("issuer", settings.issuer());
        return "home";
    }

    @GetMapping("/signed-out")
    String signedOut(Model model) {
        model.addAttribute("title", settings.title());
        model.addAttribute("logoutUrl", settings.issuer() + "/protocol/openid-connect/logout");
        model.addAttribute("clientId", settings.appCode());
        model.addAttribute("returnUrl", settings.publicUrl() + "/");
        return "signed-out";
    }

    @GetMapping("/api/me")
    @ResponseBody
    View me(Authentication authentication) {
        return view(authentication);
    }

    private View view(Authentication authentication) {
        var user = (OidcUser) authentication.getPrincipal();
        String subject = user.getSubject();
        String username = Objects.requireNonNullElse(user.getPreferredUsername(), subject);
        var account =
                business.map(
                        subject,
                        username,
                        Objects.requireNonNullElse(user.getFullName(), username));
        Map<String, Object> access =
                Map.of("roles", List.of(), "permissions", Map.of(), "menus", List.of());
        return new View(
                account.subject(),
                account.id(),
                account.username(),
                account.realName(),
                null,
                null,
                0,
                access,
                user.getClaim("organization"));
    }

    record View(
            String subject,
            long userId,
            String username,
            String realName,
            Object directory,
            Object activeTenant,
            long orgId,
            Map<String, Object> access,
            Object keycloakOrganizations) {}
}
