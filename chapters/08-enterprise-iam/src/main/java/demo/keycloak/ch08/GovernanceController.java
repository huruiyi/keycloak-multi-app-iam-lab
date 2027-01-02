package demo.keycloak.ch08;

import org.springframework.context.annotation.Profile;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Controller
@Profile("center & governance")
@RequestMapping("/governance")
class GovernanceController {
    private final GovernanceService service;

    GovernanceController(GovernanceService service) {
        this.service = service;
    }

    @GetMapping
    String page() {
        return "governance";
    }

    @GetMapping("/overview")
    @ResponseBody
    Map<String, Object> overview(
            Authentication auth, @RequestParam int tenant, @RequestParam String app) {
        return service.overview(auth.getName(), tenant, app);
    }

    @PostMapping("/actions")
    @ResponseBody
    Map<String, Object> actions(
            Authentication auth, @RequestBody GovernanceService.Command command) {
        return service.execute(auth.getName(), command);
    }

    @GetMapping("/apps/{id}")
    @ResponseBody
    Map<String, Object> app(Authentication auth, @PathVariable long id, @RequestParam int tenant) {
        String name = service.launch(auth.getName(), tenant, id);
        return Map.of(
                "name",
                name,
                "tenant",
                tenant,
                "subject",
                auth.getName(),
                "revision",
                service.revision());
    }

    @GetMapping("/revision")
    @ResponseBody
    long revision() {
        return service.revision();
    }
}
