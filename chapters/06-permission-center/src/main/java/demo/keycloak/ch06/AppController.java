package demo.keycloak.ch06;

import demo.keycloak.ch06.BusinessStore.BusinessRecord;
import demo.keycloak.ch06.DemoApplication.Settings;
import demo.keycloak.ch06.Directory.Tenant;
import demo.keycloak.ch06.Directory.UserContext;
import demo.keycloak.ch06.Permissions.Access;

import jakarta.servlet.http.HttpSession;

import org.springframework.context.annotation.Profile;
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
@Profile("!center")
class AppController {
    private static final String SELECTION = "selection";
    private final Settings settings;
    private final BusinessStore business;
    private final CenterClient center;

    AppController(Settings settings, BusinessStore business, CenterClient center) {
        this.settings = settings;
        this.business = business;
        this.center = center;
    }

    @GetMapping("/")
    String home(Authentication authentication, HttpSession session, Model model) {
        View view = view(authentication, session);
        model.addAttribute("title", settings.title());
        model.addAttribute("center", false);
        model.addAttribute("view", view);
        model.addAttribute(
                "records", view.access().allows(Permissions.READ) ? records(view) : List.of());
        return "home";
    }

    @GetMapping("/signed-out")
    String signedOut(Model model) {
        model.addAttribute("title", settings.title());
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
        var decision =
                center.authorize(authentication, selection == null ? null : selection.tenantId());
        UserContext context = decision.directory();
        Access access = decision.access();
        Tenant tenant = selection == null ? null : context.tenant(selection.tenantId());
        long orgId = 0;
        if (selection != null) {
            if (tenant == null
                    || (selection.orgId() != 0
                            && tenant.organizations().stream()
                                    .noneMatch(org -> org.id() == selection.orgId()))) {
                session.removeAttribute(SELECTION);
                tenant = null;
                access = Access.EMPTY;
            } else {
                orgId = selection.orgId();
            }
        }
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
