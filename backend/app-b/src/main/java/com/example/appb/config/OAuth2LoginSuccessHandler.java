package com.example.appb.config;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.authentication.SavedRequestAwareAuthenticationSuccessHandler;

import java.io.IOException;

public class OAuth2LoginSuccessHandler extends SavedRequestAwareAuthenticationSuccessHandler {

    private final SessionRegistry sessionRegistry;

    public OAuth2LoginSuccessHandler(SessionRegistry sessionRegistry) {
        this.sessionRegistry = sessionRegistry;
        setDefaultTargetUrl("/home");
        setAlwaysUseDefaultTargetUrl(true);
    }

    @Override
    public void onAuthenticationSuccess(
            HttpServletRequest request, HttpServletResponse response, Authentication authentication)
            throws ServletException, IOException {

        if (authentication.getPrincipal() instanceof OidcUser user) {
            var identity =
                    new Identity(user.getSubject(), user.getIdToken().getClaimAsString("sid"));
            sessionRegistry.registerNewSession(request.getSession().getId(), identity);
        }
        super.onAuthenticationSuccess(request, response, authentication);
    }

    public record Identity(String subject, String sid) {}
}
