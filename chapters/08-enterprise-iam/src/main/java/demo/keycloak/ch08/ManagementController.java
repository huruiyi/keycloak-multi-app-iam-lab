package demo.keycloak.ch08;

import java.util.*;
import jakarta.servlet.http.HttpSession;
import org.springframework.context.annotation.Profile;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import demo.keycloak.ch08.Management.*;

@RestController
@Profile("center")
@RequestMapping("/admin")
class ManagementController {
    private final Management service;

    ManagementController(Management service) {
        this.service = service;
    }

    @GetMapping("/model")
    Map<String,Object> model(Authentication auth,@RequestParam String app,@RequestParam int tenant) {
        return service.model(auth, app, tenant);
    }

    @GetMapping("/policy")
    Map<String,Object> policy(Authentication auth,@RequestParam int id) {
        return service.policy(auth, id);
    }

    @GetMapping("/usage")
    List<Map<String,Object>> usage(Authentication auth,@RequestParam int tenant,@RequestParam int menu,
                                    @RequestParam String action) {
        return service.usage(auth, tenant, menu, action);
    }

    @GetMapping("/effective")
    Decision effective(Authentication auth,@RequestParam String subject,@RequestParam String app,@RequestParam int tenant) {
        return service.effective(auth, subject, app, tenant);
    }

    @GetMapping("/events")
    List<Map<String,Object>> events(Authentication auth,@RequestParam String app,@RequestParam int tenant,
                                    @RequestParam(defaultValue="") String q,@RequestParam(defaultValue="0") int page) {
        return service.events(auth, app, tenant, q, page);
    }

    @PostMapping("/change")
    Result change(Authentication auth,@RequestBody Change c) {
        return service.change(auth, c);
    }
}
