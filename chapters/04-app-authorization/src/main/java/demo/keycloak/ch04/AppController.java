package demo.keycloak.ch04;

import demo.keycloak.ch04.BusinessStore.BusinessRecord;
import demo.keycloak.ch04.DemoApplication.Settings;
import demo.keycloak.ch04.Permissions.Access;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;
import java.util.Objects;

@Controller
class AppController {
    private static final String MAPPING_ADMIN = "00000000-0000-4000-8000-000000000103";
    private final Settings settings;
    private final BusinessStore business;
    private final Permissions permissions;

    AppController(Settings settings, BusinessStore business, Permissions permissions) {
        this.settings = settings;
        this.business = business;
        this.permissions = permissions;
    }

    @GetMapping("/")
    String home(Authentication authentication, Model model) {
        View view = view(authentication);
        model.addAttribute("title", settings.title());
        model.addAttribute("view", view);
        model.addAttribute("mappingAdmin", hasMappingAdmin(authentication));
        model.addAttribute(
                "records", view.access().allows(Permissions.READ) ? records(view) : List.of());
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

    @GetMapping("/api/records")
    @ResponseBody
    List<BusinessRecord> records(Authentication authentication) {
        return records(view(authentication));
    }

    @PostMapping("/records/{id}/approve")
    String approve(
            @PathVariable long id, Authentication authentication, RedirectAttributes redirect) {
        View view = view(authentication);
        boolean changed =
                business.approve(id, view.subject(), view.access().require(Permissions.APPROVE));
        redirect.addFlashAttribute(
                "recordNotice", changed ? "单据 #" + id + " 已通过审核。" : "单据 #" + id + " 已审核，无需重复操作。");
        return "redirect:/#records";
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

    @GetMapping("/admin/roles")
    String roles(Authentication authentication, Model model) {
        View view = requireRoleAdmin(authentication);
        model.addAttribute("title", settings.title());
        model.addAttribute("roles", permissions.catalog(settings.appCode()));
        model.addAttribute("assignedRoles", permissions.assignedRoles(settings.appCode()));
        var candidates = business.accounts();
        model.addAttribute(
                "accounts",
                candidates.stream()
                        .filter(
                                account ->
                                        account.enabled()
                                                && !account.subject().equals(view.subject()))
                        .toList());
        return "roles";
    }

    @PostMapping("/admin/roles")
    String changeRole(
            @RequestParam String target,
            @RequestParam String role,
            @RequestParam boolean grant,
            Authentication authentication,
            RedirectAttributes redirect) {
        View view = requireRoleAdmin(authentication);
        if (target.equals(view.subject())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "不能修改自己的授权");
        }
        business.requireEnabled(target);
        boolean changed = permissions.change(target, settings.appCode(), role, grant);
        String message = grant ? "已授予角色" : "已撤销角色";
        if (!changed) {
            message = grant ? "该用户已拥有此角色，无需重复授予" : "该角色已撤销，无需重复操作";
        }
        redirect.addFlashAttribute("roleNotice", message);
        redirect.addFlashAttribute("updatedUser", target);
        return "redirect:/admin/roles";
    }

    private View requireRoleAdmin(Authentication authentication) {
        View view = view(authentication);
        view.access().require(Permissions.MANAGE_ROLES);
        return view;
    }

    private boolean hasMappingAdmin(Authentication authentication) {
        return MAPPING_ADMIN.equals(authentication.getName());
    }

    private void requireMappingAdmin(Authentication authentication) {
        if (!hasMappingAdmin(authentication)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
    }

    private List<BusinessRecord> records(View view) {
        return business.records(view.subject(), view.access().require(Permissions.READ));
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
        var access = permissions.access(account.subject(), settings.appCode());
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
            Access access,
            Object keycloakOrganizations) {}
}
