package demo.keycloak.ch03;

import demo.keycloak.ch03.DemoApplication.Settings;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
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

    @GetMapping("/")
    String home(Authentication authentication, Model model) {
        View view = view(authentication);
        model.addAttribute("title", settings.title());
        model.addAttribute("peerUrl", settings.peerUrl());
        model.addAttribute("peerName", settings.appCode().equals("app-a") ? "App B" : "App A");
        model.addAttribute("view", view);
        model.addAttribute("mappingAdmin", hasMappingAdmin(authentication));
        return "home";
    }

    @GetMapping("/signed-out")
    String signedOut(Model model) {
        model.addAttribute("title", settings.title());
        return "signed-out";
    }

    @GetMapping("/api/me")
    @ResponseBody
    View me(Authentication authentication) {
        return view(authentication);
    }

    @GetMapping("/admin/accounts")
    String accounts(Authentication authentication, Model model) {
        requireMappingAdmin(authentication);
        model.addAttribute("title", settings.title());
        model.addAttribute("accounts", business.accounts());
        model.addAttribute("actor", authentication.getName());
        return "accounts";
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
