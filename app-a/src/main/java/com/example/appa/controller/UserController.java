package com.example.appa.controller;

import com.example.appa.dto.RegistrationRequest;
import com.example.appa.service.KeycloakService;
import com.example.appa.service.UserService;
import com.example.appa.service.registration.RegistrationCoordinator.RegistrationFailure;

import lombok.RequiredArgsConstructor;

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
    public String registerForm() {
        return "register";
    }

    @PostMapping("/register")
    public String register(RegistrationRequest request, RedirectAttributes flash) {
        if (!request.valid()) {
            flash.addFlashAttribute("error", "请核对用户名、邮箱和两次输入的密码");
            return "redirect:/users/register";
        }
        try {
            userService.register(request);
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
