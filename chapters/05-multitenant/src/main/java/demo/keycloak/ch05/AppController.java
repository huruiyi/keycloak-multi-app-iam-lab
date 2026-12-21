package demo.keycloak.ch05;

import demo.keycloak.ch05.BusinessStore.BusinessRecord;
import demo.keycloak.ch05.DemoApplication.Settings;
import demo.keycloak.ch05.Directory.Tenant;
import demo.keycloak.ch05.Directory.UserContext;
import demo.keycloak.ch05.Permissions.Access;

import jakarta.servlet.http.HttpSession;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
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

@Controller
class AppController {
    private static final String SELECTION = "selection";
    private final Settings settings;
    private final BusinessStore business;
    private final Directory directory;
    private final Permissions permissions;

    AppController(
            Settings settings,
            BusinessStore business,
            Directory directory,
            Permissions permissions) {
        this.settings = settings;
        this.business = business;
        this.directory = directory;
        this.permissions = permissions;
    }

    @GetMapping("/")
    String home(Authentication authentication, HttpSession session, Model model) {
        View view = view(authentication, session);
        model.addAttribute("title", settings.title());
        model.addAttribute("view", view);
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
    View me(
            Authentication authentication,
            HttpSession session,
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) Long tenantId,
            @RequestParam(required = false) Long orgId) {
        View view = view(authentication, session);
        view.requirePageScope(userId, tenantId, orgId);
        return view;
    }

    @PostMapping("/tenant")
    String selectTenant(
            @RequestParam long tenantId, Authentication authentication, HttpSession session) {
        UserContext context = view(authentication, session).directory();
        context.requireTenant(tenantId);
        session.setAttribute(SELECTION, new Selection(tenantId, 0));
        return "redirect:/";
    }

    @PostMapping("/organization")
    String selectOrganization(
            @RequestParam long tenantId,
            @RequestParam long orgId,
            Authentication authentication,
            HttpSession session,
            RedirectAttributes redirect) {
        View view = view(authentication, session);
        if (!view.matchesTenant(tenantId)) {
            return stalePage(redirect);
        }
        if (orgId != 0 && !view.memberOrgs().contains(orgId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "没有该组织的访问权限");
        }
        session.setAttribute(SELECTION, new Selection(tenantId, orgId));
        return "redirect:/";
    }

    @GetMapping("/api/records")
    @ResponseBody
    List<BusinessRecord> records(
            Authentication authentication,
            HttpSession session,
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) Long tenantId,
            @RequestParam(required = false) Long orgId) {
        View view = view(authentication, session);
        view.requirePageScope(userId, tenantId, orgId);
        return records(view);
    }

    @PostMapping("/records/{id}/approve")
    String approve(
            @PathVariable long id,
            @RequestParam long tenantId,
            @RequestParam long orgId,
            Authentication authentication,
            HttpSession session,
            RedirectAttributes redirect) {
        View view = view(authentication, session);
        if (!view.matchesTenant(tenantId) || view.orgId() != orgId) {
            return stalePage(redirect);
        }
        boolean changed =
                business.approve(
                        id,
                        view.requiredTenantId(),
                        view.orgId(),
                        view.memberOrgs(),
                        view.subject(),
                        view.access().require(Permissions.APPROVE));
        redirect.addFlashAttribute(
                "recordNotice", changed ? "单据 #" + id + " 已通过审核。" : "单据 #" + id + " 已审核，无需重复操作。");
        return "redirect:/#records";
    }

    private String stalePage(RedirectAttributes redirect) {
        redirect.addFlashAttribute("contextNotice", "租户或组织已在其他页面切换，本次操作未执行。请核对当前范围后再操作。");
        return "redirect:/";
    }

    @GetMapping("/admin/roles")
    String roles(
            @RequestParam(name = "tenantId", required = false) Long expectedTenant,
            @RequestParam(required = false) Long userId,
            Authentication authentication,
            HttpSession session,
            Model model,
            RedirectAttributes redirect) {
        View view = view(authentication, session);
        view.requirePageScope(userId, null, null);
        if (expectedTenant != null && !view.matchesTenant(expectedTenant)) {
            return stalePage(redirect);
        }
        view.access().require(Permissions.MANAGE_ROLES);
        model.addAttribute("title", settings.title());
        model.addAttribute("roles", permissions.catalog(settings.appCode()));
        long tenantId = view.requiredTenantId();
        model.addAttribute(
                "assignedRoles", permissions.assignedRoles(settings.appCode(), tenantId));
        var candidates = directory.members(tenantId);
        model.addAttribute(
                "accounts",
                candidates.stream()
                        .filter(account -> !account.subject().equals(view.subject()))
                        .toList());
        model.addAttribute("tenant", view.activeTenant());
        return "roles";
    }

    @PostMapping("/admin/roles")
    String changeRole(
            @RequestParam String target,
            @RequestParam String role,
            @RequestParam boolean grant,
            @RequestParam long tenantId,
            Authentication authentication,
            HttpSession session,
            RedirectAttributes redirect) {
        View view = view(authentication, session);
        if (!view.matchesTenant(tenantId)) {
            return stalePage(redirect);
        }
        view.access().require(Permissions.MANAGE_ROLES);
        if (target.equals(view.subject())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "不能修改自己的授权");
        }
        directory.requireMember(target, view.requiredTenantId());
        boolean changed =
                permissions.change(
                        target, view.requiredTenantId(), settings.appCode(), role, grant);
        String message = grant ? "已授予角色" : "已撤销角色";
        if (!changed) {
            message = grant ? "该用户已拥有此角色，无需重复授予" : "该角色已撤销，无需重复操作";
        }
        redirect.addFlashAttribute("roleNotice", message);
        redirect.addFlashAttribute("updatedUser", target);
        redirect.addAttribute("tenantId", tenantId);
        redirect.addAttribute("userId", view.userId());
        return "redirect:/admin/roles";
    }

    private List<BusinessRecord> records(View view) {
        return business.records(
                view.requiredTenantId(),
                view.orgId(),
                view.memberOrgs(),
                view.subject(),
                view.access().require(Permissions.READ));
    }

    private View view(Authentication authentication, HttpSession session) {
        String subject = authentication.getName();
        Selection selection = (Selection) session.getAttribute(SELECTION);
        UserContext context = directory.context(subject);
        Tenant tenant = selection == null ? null : context.tenant(selection.tenantId());
        long orgId = 0;
        if (selection != null) {
            if (tenant == null
                    || (selection.orgId() != 0
                            && tenant.organizations().stream()
                                    .noneMatch(org -> org.id() == selection.orgId()))) {
                session.removeAttribute(SELECTION);
                tenant = null;
            } else {
                orgId = selection.orgId();
            }
        }
        Access access =
                tenant == null
                        ? Access.EMPTY
                        : permissions.access(subject, tenant.id(), settings.appCode());
        var profile = context.profile();
        return new View(
                subject,
                profile.id(),
                profile.username(),
                profile.realName(),
                context,
                tenant,
                orgId,
                access,
                null);
    }

    record Selection(long tenantId, long orgId) {}

    record View(
            String subject,
            long userId,
            String username,
            String realName,
            UserContext directory,
            Tenant activeTenant,
            long orgId,
            Access access,
            Object keycloakOrganizations) {
        boolean matchesTenant(long tenantId) {
            return activeTenant != null && activeTenant.id() == tenantId;
        }

        // 页面参数只用于核对范围。直接访问 API 仍按当前会话和实际权限查询。
        void requirePageScope(Long expectedUser, Long expectedTenant, Long expectedOrg) {
            if (expectedUser != null && expectedUser != userId) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT, "登录账号已切换，原页面已过期。请返回应用，核对当前账号后再查看。");
            }
            long currentTenant = activeTenant == null ? 0 : activeTenant.id();
            if ((expectedTenant != null && expectedTenant != currentTenant)
                    || (expectedOrg != null && expectedOrg != orgId)) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT, "租户或组织已切换，原页面已过期。请返回应用，核对当前范围后再查看。");
            }
        }

        long requiredTenantId() {
            if (activeTenant == null) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "请先选择可用租户");
            }
            return activeTenant.id();
        }

        List<Long> memberOrgs() {
            return activeTenant == null
                    ? List.of()
                    : activeTenant.organizations().stream()
                            .map(Directory.Organization::id)
                            .toList();
        }
    }
}
