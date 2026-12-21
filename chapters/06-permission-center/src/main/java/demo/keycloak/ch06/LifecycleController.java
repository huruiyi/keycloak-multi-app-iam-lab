package demo.keycloak.ch06;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@org.springframework.context.annotation.Profile("center")
class LifecycleController {
    private final LifecycleService service;

    LifecycleController(LifecycleService service) {
        this.service = service;
    }

    @GetMapping("/admin")
    String dashboard(Authentication authentication, Model model) {
        model.addAllAttributes(service.dashboard(authentication.getName()));
        return "lifecycle";
    }

    private String userPage(RedirectAttributes redirect, String target, String message) {
        redirect.addFlashAttribute("selectedUser", target);
        redirect.addFlashAttribute("message", message);
        return "redirect:/admin";
    }

    @PostMapping("/admin/create")
    String create(
            Authentication authentication,
            @RequestParam String username,
            @RequestParam String realName,
            @RequestParam String email,
            RedirectAttributes redirect) {
        String subject = service.create(authentication.getName(), username, realName, email);
        return userPage(redirect, subject, "账号已创建，请设置临时密码并分配租户和角色");
    }

    @PostMapping("/admin/profile")
    String profile(
            Authentication authentication,
            @RequestParam String target,
            @RequestParam String realName,
            @RequestParam String email,
            @RequestParam(defaultValue = "") String phone,
            RedirectAttributes redirect) {
        service.profile(authentication.getName(), target, realName, email, phone);
        return userPage(redirect, target, "用户资料已保存");
    }

    @PostMapping("/admin/status")
    String setStatus(
            Authentication authentication,
            @RequestParam String target,
            @RequestParam String action,
            RedirectAttributes redirect) {
        service.setStatus(authentication.getName(), target, action);
        return userPage(redirect, target, "账号状态已更新");
    }

    @PostMapping("/admin/password")
    String password(
            Authentication authentication,
            @RequestParam String target,
            @RequestParam String password,
            RedirectAttributes redirect) {
        service.password(authentication.getName(), target, password);
        return userPage(redirect, target, "已设置临时密码并清除登录会话");
    }

    @PostMapping("/admin/sessions")
    String sessions(
            Authentication authentication,
            @RequestParam String target,
            RedirectAttributes redirect) {
        service.sessions(authentication.getName(), target);
        return userPage(redirect, target, "已清除该用户的 SSO 会话");
    }

    @PostMapping("/admin/membership")
    String membership(
            Authentication authentication,
            @RequestParam String target,
            @RequestParam long tenant,
            @RequestParam long organization,
            @RequestParam boolean grant,
            @RequestParam(defaultValue = "false") boolean confirmed,
            RedirectAttributes redirect) {
        String message =
                service.membership(
                        authentication.getName(), target, tenant, organization, grant, confirmed);
        redirect.addFlashAttribute("message", message);
        redirect.addFlashAttribute("selectedUser", target);
        redirect.addFlashAttribute("selectedTenant", tenant);
        return "redirect:/admin#membership";
    }

    @PostMapping("/admin/authorization")
    String authorization(
            Authentication authentication,
            @RequestParam String target,
            @RequestParam long tenant,
            @RequestParam String app,
            @RequestParam String role,
            @RequestParam boolean grant,
            RedirectAttributes redirect) {
        String result =
                service.authorization(authentication.getName(), target, tenant, app, role, grant);
        redirect.addFlashAttribute("selectedUser", target);
        redirect.addFlashAttribute("selectedTenant", tenant);
        redirect.addFlashAttribute("selectedApp", app);
        redirect.addFlashAttribute("message", result);
        return "redirect:/admin#authorization";
    }
}
