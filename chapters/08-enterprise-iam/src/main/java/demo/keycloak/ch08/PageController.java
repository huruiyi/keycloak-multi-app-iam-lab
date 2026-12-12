package demo.keycloak.ch08;

import demo.keycloak.ch08.DemoApplication.Settings;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.UriComponentsBuilder;

@Controller
class PageController {
    private final Settings settings;
    PageController(Settings settings) { this.settings=settings; }

    @GetMapping("/")
    String home(Authentication auth, Model model) {
        var principal=(OidcUser)auth.getPrincipal();
        model.addAttribute("user",principal.getPreferredUsername());
        model.addAttribute("title",settings.title());
        model.addAttribute("app",settings.appCode());
        return "index";
    }

    @GetMapping("/signed-out")
    String signedOut(Authentication auth, Model model) {
        if (auth != null) return "redirect:/";
        model.addAttribute("title", settings.title());
        model.addAttribute("all", false);
        // 本地会话已结束，此时由 Keycloak 确认是否退出整个单点登录会话。
        model.addAttribute("logoutUrl", UriComponentsBuilder.fromUriString(settings.logoutEndpoint())
                .queryParam("client_id", settings.appCode())
                .queryParam("post_logout_redirect_uri", settings.signedOutUrl())
                .build().encode().toUriString());
        return "signed-out";
    }

    @GetMapping("/signed-out/all")
    String signedOutAll(Authentication auth, Model model) {
        if (auth != null) return "redirect:/";
        model.addAttribute("all", true);
        return "signed-out";
    }
}

@RestControllerAdvice
class Errors {
    @ExceptionHandler(ResponseStatusException.class)
    org.springframework.http.ResponseEntity<?> status(ResponseStatusException e) {
        return org.springframework.http.ResponseEntity.status(e.getStatusCode())
            .body(java.util.Map.of("message",e.getReason()==null ? "请求失败" : e.getReason()));
    }
    @ExceptionHandler({org.springframework.dao.DataIntegrityViolationException.class,IllegalArgumentException.class})
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    java.util.Map<String,String> invalid() {
        return java.util.Map.of("message","数据重复或格式无效，请核对名称、编码和关联项。");
    }
}
