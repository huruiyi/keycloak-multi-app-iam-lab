package demo.keycloak.ch03;

import demo.keycloak.ch03.DemoApplication.Settings;

import jakarta.servlet.DispatcherType;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.oauth2.client.OidcBackChannelLogoutHandler;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.oidc.session.InMemoryOidcSessionRegistry;
import org.springframework.security.oauth2.client.oidc.session.OidcSessionRegistry;
import org.springframework.security.oauth2.client.oidc.web.logout.OidcClientInitiatedLogoutSuccessHandler;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.security.web.session.HttpSessionEventPublisher;

import java.util.Map;

@Configuration(proxyBeanMethods = false)
class SecurityConfig {
    @Bean
    ClientRegistrationRepository clients(Settings settings) {
        var client =
                ClientRegistration.withRegistrationId("keycloak")
                        .clientId(settings.appCode())
                        .clientSecret(settings.clientSecret())
                        .clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC)
                        .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                        .redirectUri(settings.publicUrl() + "/login/oauth2/code/{registrationId}")
                        .scope("openid", "profile", "email")
                        .authorizationUri(settings.issuer() + "/protocol/openid-connect/auth")
                        .issuerUri(settings.issuer())
                        .tokenUri(settings.oidcEndpoint("token"))
                        .jwkSetUri(settings.oidcEndpoint("certs"))
                        .userInfoUri(settings.oidcEndpoint("userinfo"))
                        .userNameAttributeName("sub")
                        .providerConfigurationMetadata(
                                Map.of(
                                        "end_session_endpoint",
                                        settings.issuer() + "/protocol/openid-connect/logout"))
                        .clientName("Keycloak")
                        .build();
        return new InMemoryClientRegistrationRepository(client);
    }

    @Bean
    OidcSessionRegistry oidcSessions() {
        return new InMemoryOidcSessionRegistry();
    }

    @Bean
    HttpSessionEventPublisher sessionEvents() {
        return new HttpSessionEventPublisher();
    }

    @Bean
    OidcBackChannelLogoutHandler backChannel(Settings settings, OidcSessionRegistry sessions) {
        var handler = new OidcBackChannelLogoutHandler(sessions);
        handler.setSessionCookieName(settings.sessionCookie());
        return handler;
    }

    @Bean
    SecurityFilterChain browserSecurity(HttpSecurity http, ClientRegistrationRepository clients) {
        var logout = new OidcClientInitiatedLogoutSuccessHandler(clients);
        logout.setPostLogoutRedirectUri("{baseUrl}/signed-out");
        return http.authorizeHttpRequests(
                        auth ->
                                auth.dispatcherTypeMatchers(DispatcherType.ERROR)
                                        .permitAll()
                                        .requestMatchers("/signed-out", "/app.css")
                                        .permitAll()
                                        .anyRequest()
                                        .authenticated())
                .exceptionHandling(
                        errors ->
                                errors.accessDeniedHandler(
                                        (request, response, denied) -> {
                                            // 会话已结束时，旧页再次退出无需登录。换号后的旧表单仍须拒绝。
                                            if (denied instanceof CsrfException
                                                    && "POST".equals(request.getMethod())
                                                    && "/logout".equals(request.getServletPath())
                                                    && SecurityContextHolder.getContext()
                                                                    .getAuthentication()
                                                            == null) {
                                                response.sendRedirect(
                                                        request.getContextPath()
                                                                + "/signed-out?expired");
                                                return;
                                            }
                                            response.sendError(403);
                                        }))
                .oauth2Login(Customizer.withDefaults())
                .oidcLogout(oidc -> oidc.backChannel(Customizer.withDefaults()))
                .logout(config -> config.logoutSuccessHandler(logout))
                .build();
    }
}
