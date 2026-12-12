package demo.keycloak.ch08;

import demo.keycloak.ch08.DemoApplication.Settings;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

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
    String signedOut(Model model) {
        model.addAttribute("title", settings.title());
        model.addAttribute("logoutUrl", settings.issuer() + "/protocol/openid-connect/logout");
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
