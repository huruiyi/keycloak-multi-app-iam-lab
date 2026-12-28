package com.example.appa.controller;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.ResponseBody;

import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

@Controller
public class HomeController {

    public record DebugRow(String field, String value, String cst) {
        private static final DateTimeFormatter UTC = DateTimeFormatter
                .ofPattern("yyyy-MM-dd HH:mm:ss 'UTC'").withZone(ZoneOffset.UTC);
        private static final DateTimeFormatter CHINA = DateTimeFormatter
                .ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZoneId.of("Asia/Shanghai"));

        static DebugRow value(String field, String value) {
            return new DebugRow(field, value, "—");
        }

        static DebugRow time(String field, Instant instant) {
            return new DebugRow(field, UTC.format(instant), CHINA.format(instant));
        }
    }

    private final String otherAppUrl;

    public HomeController(@Value("${navigation.peer-url}") String otherAppUrl) {
        this.otherAppUrl = otherAppUrl;
    }

    @ModelAttribute("otherAppUrl")
    public String otherAppUrl() {
        return otherAppUrl;
    }

    @GetMapping("/")
    public String index(@AuthenticationPrincipal OidcUser user, Model model) {
        if (user != null) {
            // 用户已登录，传递用户信息到模板
            model.addAttribute("authenticated", true);
            model.addAttribute("username", user.getPreferredUsername());
            model.addAttribute("app", "App A");
        } else {
            model.addAttribute("authenticated", false);
        }
        return "index";
    }

    @GetMapping("/home")
    public String home(
            @AuthenticationPrincipal OidcUser user, Model model, HttpServletRequest request) {
        if (user == null) {
            return "redirect:/oauth2/authorization/keycloak";
        }

        var session = request.getSession();
        List<DebugRow> debugInfo = new ArrayList<>();
        debugInfo.add(DebugRow.value("认证状态", "已认证"));
        debugInfo.add(DebugRow.time("当前时间", Instant.now()));
        debugInfo.add(DebugRow.value("会话 ID", "已隐藏"));
        debugInfo.add(DebugRow.time("会话创建时间", Instant.ofEpochMilli(session.getCreationTime())));
        debugInfo.add(DebugRow.time("会话最后访问", Instant.ofEpochMilli(session.getLastAccessedTime())));
        debugInfo.add(DebugRow.value("会话是否新建", Boolean.toString(session.isNew())));
        if (user.getPreferredUsername() != null) {
            debugInfo.add(DebugRow.value("用户名", user.getPreferredUsername()));
        }
        if (user.getSubject() != null) {
            debugInfo.add(DebugRow.value("用户 ID", user.getSubject()));
        }
        if (user.getIssuedAt() != null) {
            debugInfo.add(DebugRow.time("Token 签发时间", user.getIssuedAt()));
        }
        if (user.getExpiresAt() != null) {
            debugInfo.add(DebugRow.time("Token 过期时间", user.getExpiresAt()));
        }

        model.addAttribute("username", user.getPreferredUsername());
        model.addAttribute("email", user.getEmail());
        model.addAttribute("name", user.getFullName());
        model.addAttribute("app", "App A");
        model.addAttribute("accessHost", request.getServerName());
        model.addAttribute("accessPort", request.getServerPort());
        model.addAttribute("debugInfo", debugInfo);

        return "home";
    }

    @GetMapping("/logout")
    public String logoutPage() {
        // 这个方法只用于显示登出确认页面，不执行实际登出
        return "logout";
    }

    @GetMapping("/logout-success")
    public String logoutSuccess() {
        return "logout-success";
    }

    @GetMapping("/api/session/status")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> sessionStatus(
            @AuthenticationPrincipal OidcUser user, HttpServletRequest request) {
        Map<String, Object> status = new HashMap<>();

        status.put("authenticated", user != null);
        status.put("sessionId", "已隐藏");
        var session = request.getSession(false);
        status.put(
                "sessionCreationTime",
                session == null ? null : new Date(session.getCreationTime()));
        status.put(
                "sessionLastAccessTime",
                session == null ? null : new Date(session.getLastAccessedTime()));
        status.put("timestamp", System.currentTimeMillis());

        if (user != null) {
            status.put("username", user.getPreferredUsername());
            status.put("userId", user.getSubject());
        }

        return ResponseEntity.ok()
                .cacheControl(org.springframework.http.CacheControl.noStore())
                .body(status);
    }

    @GetMapping("/api/cross-app/auth-check")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> crossAppAuthCheck(
            @AuthenticationPrincipal OidcUser user, HttpServletRequest request) {
        Map<String, Object> status = new HashMap<>();

        status.put("authenticated", user != null);
        status.put("app", "App A");
        status.put("timestamp", System.currentTimeMillis());

        if (user != null) {
            status.put("username", user.getPreferredUsername());
        }

        // 获取请求来源
        String origin = request.getHeader("Origin");
        String allowedOrigin = "http://appb.tbk.com"; // 明确指定允许的源

        return ResponseEntity.ok()
                .header("Access-Control-Allow-Origin", allowedOrigin)
                .header("Access-Control-Allow-Methods", "GET, OPTIONS")
                .header("Access-Control-Allow-Headers", "Content-Type")
                .header("Access-Control-Allow-Credentials", "true")
                .body(status);
    }

    @RequestMapping(value = "/api/cross-app/auth-check", method = RequestMethod.OPTIONS)
    @ResponseBody
    public ResponseEntity<Void> crossAppAuthCheckOptions(HttpServletRequest request) {
        String allowedOrigin = "http://appb.tbk.com";

        return ResponseEntity.ok()
                .header("Access-Control-Allow-Origin", allowedOrigin)
                .header("Access-Control-Allow-Methods", "GET, OPTIONS")
                .header("Access-Control-Allow-Headers", "Content-Type")
                .header("Access-Control-Allow-Credentials", "true")
                .header("Access-Control-Max-Age", "3600")
                .build();
    }
}
