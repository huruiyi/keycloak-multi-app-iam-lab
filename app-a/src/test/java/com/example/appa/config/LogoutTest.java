package com.example.appa.config;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.appa.controller.BackchannelLogoutController;
import com.example.appa.controller.GlobalExceptionHandler;
import com.example.appa.service.LogoutService;

import org.junit.jupiter.api.Test;
import org.springframework.security.core.session.SessionRegistryImpl;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.Instant;
import java.util.List;
import java.util.Map;

class LogoutTest {
    private static final String PATH = "/logout/connect/back-channel/keycloak";
    private static final String CLIENT = "app-a";

    private Jwt.Builder notification() {
        return Jwt.withTokenValue("test")
                .header("typ", "logout+jwt")
                .subject("user")
                .audience(List.of(CLIENT))
                .issuedAt(Instant.now())
                .jti("event-1")
                .claim("sid", "first")
                .claim(
                        "events",
                        Map.of("http://schemas.openid.net/event/backchannel-logout", Map.of()));
    }

    @Test
    void onlyLogoutEventsForThisClientAreAccepted() {
        LogoutTokenJwtDecoder.validate(notification().build(), CLIENT);
        for (var bad :
                List.of(
                        notification().audience(List.of("other")),
                        notification().claim("nonce", "n"),
                        notification().claim("events", Map.of()),
                        notification().claim("sid", ""),
                        notification().subject(" "),
                        notification().issuedAt(Instant.now().plusSeconds(180)),
                        notification().issuedAt(Instant.now().minusSeconds(600)))) {
            assertThrows(
                    BadJwtException.class,
                    () -> LogoutTokenJwtDecoder.validate(bad.build(), CLIENT));
        }
    }

    @Test
    void invalidOrRepeatedLogoutCannotAffectOtherSessions() throws Exception {
        var registry = new SessionRegistryImpl();
        registry.registerNewSession("A", new OAuth2LoginSuccessHandler.Identity("user", "first"));
        registry.registerNewSession("B", new OAuth2LoginSuccessHandler.Identity("user", "second"));
        registry.registerNewSession("C", new OAuth2LoginSuccessHandler.Identity("other", "first"));
        var controller =
                new BackchannelLogoutController(
                        new LogoutService(registry),
                        token -> {
                            if (!"valid".equals(token)) {
                                throw new BadJwtException("invalid");
                            }
                            return notification().build();
                        });
        var mvc =
                MockMvcBuilders.standaloneSetup(controller)
                        .setControllerAdvice(new GlobalExceptionHandler())
                        .build();
        mvc.perform(post(PATH)).andExpect(status().isBadRequest());
        mvc.perform(post(PATH).param("logout_token", "bad")).andExpect(status().isBadRequest());
        assertFalse(registry.getSessionInformation("A").isExpired());
        for (int i = 0; i < 2; i++) {
            mvc.perform(post(PATH).param("logout_token", "valid")).andExpect(status().isOk());
            assertTrue(registry.getSessionInformation("A").isExpired());
            assertFalse(registry.getSessionInformation("B").isExpired());
            assertFalse(registry.getSessionInformation("C").isExpired());
        }
    }
}
