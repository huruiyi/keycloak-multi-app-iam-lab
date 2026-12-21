package demo.keycloak.ch06;

import demo.keycloak.ch06.AppController.View;
import demo.keycloak.ch06.DemoApplication.Settings;
import demo.keycloak.ch06.Permissions.Access;

import org.springframework.context.annotation.Profile;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

@Controller
@Profile("center")
class CenterController {
    private final Settings settings;
    private final Directory directory;

    CenterController(Settings settings, Directory directory) {
        this.settings = settings;
        this.directory = directory;
    }

    @GetMapping("/")
    String home(Authentication authentication, Model model) {
        model.addAttribute("title", settings.title());
        model.addAttribute("center", true);
        model.addAttribute("view", me(authentication, null));
        return "home";
    }

    @GetMapping("/api/me")
    @ResponseBody
    View me(Authentication authentication, @RequestParam(required = false) Long userId) {
        var context = directory.context(authentication.getName());
        var profile = context.profile();
        var view =
                new View(
                        profile.keycloakUserId(),
                        profile.id(),
                        profile.username(),
                        profile.realName(),
                        context,
                        null,
                        0,
                        Access.EMPTY,
                        null);
        view.requirePageScope(userId, null, null);
        return view;
    }

    @GetMapping("/signed-out")
    String signedOut(Model model) {
        model.addAttribute("title", settings.title());
        return "signed-out";
    }
}
