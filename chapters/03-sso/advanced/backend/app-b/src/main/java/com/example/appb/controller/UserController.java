package com.example.appb.controller;

import com.example.appb.dto.RegistrationRequest;
import com.example.appb.service.KeycloakService;
import com.example.appb.service.UserService;
import com.example.appb.service.registration.RegistrationCoordinator.RegistrationFailure;

import lombok.RequiredArgsConstructor;
import jakarta.servlet.http.HttpSession;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.RequestParam;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequiredArgsConstructor
@RequestMapping("/users")
public class UserController {
    private final UserService userService;
    private final KeycloakService keycloakService;

    @GetMapping("/register")
    public String registerForm(HttpSession session, Model model) {
        UUID key = UUID.randomUUID();
        synchronized (session) {
            Set<UUID> keys = keys(session);
            while (keys.size() >= 16) keys.remove(keys.iterator().next());
            keys.add(key);
            session.setAttribute("registration.keys", keys);
        }
        model.addAttribute("registrationKey", key);
        return "register";
    }

    @SuppressWarnings("unchecked")
    private Set<UUID> keys(HttpSession session) {
        Object value = session.getAttribute("registration.keys");
        return value instanceof Set<?> ? new LinkedHashSet<>((Set<UUID>) value) : new LinkedHashSet<>();
    }

    private UUID authorizedKey(HttpSession session, String key) {
        if (key == null) return null;
        try {
            UUID id = UUID.fromString(key);
            synchronized (session) { return keys(session).contains(id) ? id : null; }
        } catch (IllegalArgumentException invalid) { return null; }
    }

    @GetMapping("/register/status")
    public ResponseEntity<java.util.Map<String,String>> registrationStatus(
            @RequestParam("key") String key, HttpSession session) {
        UUID id = authorizedKey(session,key);
        if (id == null) return ResponseEntity.notFound().build();
        try {
            return ResponseEntity.ok().cacheControl(org.springframework.http.CacheControl.noStore())
                    .body(java.util.Map.of("status", userService.registrationStatus(id)));
        } catch (RuntimeException unavailable) { return ResponseEntity.status(503).build(); }
    }

    @PostMapping("/register")
    public String register(RegistrationRequest request, @RequestParam(value="registrationKey",required=false) String key,
                           HttpSession session, RedirectAttributes flash) {
        UUID requestId=authorizedKey(session,key);
        if (requestId == null) {
            flash.addFlashAttribute("error", "注册表单已失效，请刷新页面");
            return "redirect:/users/register";
        }
        if (!request.valid()) {
            flash.addFlashAttribute("error", "请核对用户名、邮箱和两次输入的密码");
            return "redirect:/users/register";
        }
        try {
            userService.register(request, requestId);
            flash.addFlashAttribute("registrationSuccess", true);
            flash.addFlashAttribute("username", request.username());
            return "redirect:/users/registration-success";
        } catch (org.springframework.dao.DuplicateKeyException duplicate) {
            flash.addFlashAttribute("error", "用户名或邮箱已存在，请联系管理员核对关联");
        } catch (RegistrationFailure safe) {
            flash.addFlashAttribute("error", safe.getMessage());
        } catch (RuntimeException unavailable) {
            flash.addFlashAttribute("error", "注册未完成，请联系管理员核对账户后再试");
        }
        return "redirect:/users/register";
    }

    @GetMapping("/registration-success")
    public String registrationSuccess() {
        return "registration-success";
    }

    @GetMapping("/test-keycloak")
    public ResponseEntity<String> testKeycloakConnection() {
        try {
            keycloakService.isUsernameExists("admin");
            return ResponseEntity.ok("Keycloak连接成功");
        } catch (RuntimeException unavailable) {
            return ResponseEntity.status(503).body("Keycloak暂不可用");
        }
    }
}
