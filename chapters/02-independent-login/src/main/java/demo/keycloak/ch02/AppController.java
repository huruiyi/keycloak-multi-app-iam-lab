package demo.keycloak.ch02;

import demo.keycloak.ch02.BusinessStore.BusinessRecord;
import demo.keycloak.ch02.DemoApplication.Settings;
import demo.keycloak.ch02.Permissions.Access;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

@Controller
class AppController {
    private final Settings settings;
    private final BusinessStore business;
    private final Permissions permissions;

    AppController(Settings settings, BusinessStore business, Permissions permissions) {
        this.settings = settings;
        this.business = business;
        this.permissions = permissions;
    }

    @GetMapping("/login")
    String login(Model model) {
        model.addAttribute("title", settings.title());
        model.addAttribute("seedUser", settings.seedUser());
        return "login";
    }

    @GetMapping("/")
    String home(Authentication authentication, Model model) {
        View view = view(authentication);
        model.addAttribute("title", settings.title());
        model.addAttribute("view", view);
        model.addAttribute(
                "records", view.access().allows(Permissions.READ) ? records(view) : List.of());
        return "home";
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

    @PostMapping("/records/demo")
    String createDemo(Authentication authentication, RedirectAttributes redirect) {
        View view = view(authentication);
        view.access().require(Permissions.READ);
        view.access().require(Permissions.APPROVE);
        String title = "app-b".equals(settings.appCode()) ? "供应商申请 · 演示" : "采购单 · 演示";
        long id = business.createDemo(view.subject(), title);
        redirect.addFlashAttribute("recordNotice", "已生成演示单据 #" + id);
        return "redirect:/#records";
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

    private List<BusinessRecord> records(View view) {
        return business.records(view.subject(), view.access().require(Permissions.READ));
    }

    private View view(Authentication authentication) {
        var account = business.requireEnabled(authentication.getName());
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
                null);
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
