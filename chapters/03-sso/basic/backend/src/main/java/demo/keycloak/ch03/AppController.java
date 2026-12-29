package demo.keycloak.ch03;

import demo.keycloak.ch03.DemoApplication.Settings;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Controller;
import org.springframework.http.ResponseEntity;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;
import java.util.Objects;

@Controller
class AppController {
    private static final String MAPPING_ADMIN = "00000000-0000-4000-8000-000000000103";
    private final Settings settings;
    private final BusinessStore business;

    AppController(Settings settings, BusinessStore business) {
        this.settings = settings;
        this.business = business;
    }

    // Nginx serves these files only after Spring has admitted the page request.
    private ResponseEntity<Void> page(String filename) {
        return ResponseEntity.ok().header("X-Accel-Redirect", "/_pages/" + filename).build();
    }

    @GetMapping("/")
    ResponseEntity<Void> home(Authentication user) {
        view(user);
        return page("home.html");
    }

    @GetMapping("/signed-out")
    ResponseEntity<Void> signedOut() {
        return page("signed-out.html");
    }

    @GetMapping("/api/session")
    @ResponseBody
    Session session(Authentication user, CsrfToken csrf) {
        var oidc = (OidcUser) user.getPrincipal();
        return new Session(settings.title(), settings.peerUrl(),
                settings.appCode().equals("app-a") ? "App B" : "App A",
                oidc.getPreferredUsername(), user.getName(), hasMappingAdmin(user),
                csrf.getParameterName(), csrf.getToken());
    }

    record Session(String title, String peerUrl, String peerName, String username, String subject,
                   boolean mappingAdmin, String csrfParameter, String csrfToken) {}

    @GetMapping("/api/me")
    @ResponseBody
    View me(Authentication authentication) {
        return view(authentication);
    }

    @GetMapping("/admin/accounts")
    ResponseEntity<Void> accountsPage(Authentication user) {
        requireMappingAdmin(user);
        return page("accounts.html");
    }

    @GetMapping("/api/accounts")
    @ResponseBody
    List<BusinessStore.Account> accounts(Authentication user) {
        requireMappingAdmin(user);
        return business.accounts();
    }

    @PostMapping("/admin/accounts")
    String account(
            @RequestParam String target,
            @RequestParam boolean enabled,
            Authentication authentication) {
        requireMappingAdmin(authentication);
        if (target.equals(authentication.getName())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "不能修改自己的状态");
        }
        business.setEnabled(target, enabled);
        return "redirect:/admin/accounts";
    }

    private boolean hasMappingAdmin(Authentication authentication) {
        return MAPPING_ADMIN.equals(authentication.getName());
    }

    private void requireMappingAdmin(Authentication authentication) {
        if (!hasMappingAdmin(authentication)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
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
