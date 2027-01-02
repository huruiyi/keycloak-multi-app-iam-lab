package demo.keycloak.ch08;

import demo.keycloak.ch08.DemoApplication.Settings;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.FormPostRedirectStrategy;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.UriComponentsBuilder;

import java.io.IOException;

@Controller
class PageController {
    private final Settings settings;

    PageController(Settings settings) {
        this.settings = settings;
    }

    @org.springframework.beans.factory.annotation.Value("${demo.stage:8}")
    private int stage;

    @GetMapping("/")
    String home(Authentication auth, Model model) {
        var principal = (OidcUser) auth.getPrincipal();
        model.addAttribute("stage", stage);
        model.addAttribute("user", principal.getPreferredUsername());
        model.addAttribute("title", settings.title());
        model.addAttribute("app", settings.appCode());
        return "index";
    }

    @PostMapping("/switch-account")
    void switchAccount(
            Authentication auth, HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        if (auth != null) {
            // 旧标签页不能退出后来登录的账号。
            response.sendError(HttpStatus.FORBIDDEN.value());
            return;
        }
        var session = request.getSession();
        var hint = (String) session.getAttribute(SecurityConfig.LOGOUT_HINT);
        session.invalidate();

        // 只使用本应用配置的回调。没有原会话提示时由 Keycloak 确认退出。
        var logout =
                UriComponentsBuilder.fromUriString(settings.logoutEndpoint())
                        .queryParam("client_id", settings.appCode())
                        .queryParam("post_logout_redirect_uri", settings.signedOutUrl());
        if (hint != null) {
            logout.queryParam("id_token_hint", hint);
        }
        new FormPostRedirectStrategy()
                .sendRedirect(request, response, logout.build().encode().toUriString());
    }

    @GetMapping("/signed-out/all")
    String afterLogout(Authentication auth) {
        // 沿用已注册的登出回调，直接开始新的授权流程，不展示中间页。
        return auth == null ? "redirect:/oauth2/authorization/keycloak" : "redirect:/";
    }

    @GetMapping("/signed-out")
    String signedOut(Authentication auth, Model model) {
        if (auth != null) {
            return "redirect:/";
        }
        model.addAttribute("title", settings.title());
        return "signed-out";
    }
}

@RestControllerAdvice
class Errors {
    static ResponseStatusException response(BusinessException error) {
        var status =
                switch (error.kind) {
                    case DENIED -> HttpStatus.FORBIDDEN;
                    case INVALID -> HttpStatus.BAD_REQUEST;
                    case LOGIN_REQUIRED -> HttpStatus.UNAUTHORIZED;
                    case UPSTREAM -> HttpStatus.BAD_GATEWAY;
                    case CONFLICT -> HttpStatus.CONFLICT;
                };
        return new ResponseStatusException(status, error.getMessage(), error);
    }

    @ExceptionHandler(BusinessException.class)
    org.springframework.http.ResponseEntity<?> business(BusinessException error) {
        return status(response(error));
    }

    @ExceptionHandler(ResponseStatusException.class)
    org.springframework.http.ResponseEntity<?> status(ResponseStatusException e) {
        return org.springframework.http.ResponseEntity.status(e.getStatusCode())
                .body(
                        java.util.Map.of(
                                "message",
                                e.getStatusCode().is5xxServerError()
                                        ? "服务暂时不可用，请稍后重试。"
                                        : e.getReason() == null ? "请求失败" : e.getReason()));
    }

    @ExceptionHandler({
        org.springframework.dao.DataIntegrityViolationException.class,
        IllegalArgumentException.class
    })
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    java.util.Map<String, String> invalid() {
        return java.util.Map.of("message", "数据重复或格式无效，请核对名称、编码和关联项。");
    }
}
