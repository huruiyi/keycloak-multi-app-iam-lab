package demo.keycloak.ch08;

import demo.keycloak.ch08.DemoApplication.Settings;

import jakarta.servlet.DispatcherType;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.oauth2.client.OidcBackChannelLogoutHandler;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.oidc.session.InMemoryOidcSessionRegistry;
import org.springframework.security.oauth2.client.oidc.session.OidcSessionRegistry;
import org.springframework.security.oauth2.client.oidc.web.logout.OidcClientInitiatedLogoutSuccessHandler;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.SavedRequestAwareAuthenticationSuccessHandler;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.security.web.session.HttpSessionEventPublisher;

import java.util.Map;

@Configuration(proxyBeanMethods = false)
class SecurityConfig {
    static final String LOGOUT_HINT = SecurityConfig.class.getName() + ".logoutHint";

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
                                Map.of("end_session_endpoint", settings.logoutEndpoint()))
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
    SecurityFilterChain browserSecurity(
            HttpSecurity http, ClientRegistrationRepository clients, Settings settings) {
        var home = new SavedRequestAwareAuthenticationSuccessHandler();
        home.setAlwaysUseDefaultTargetUrl(true);
        var singleLogout = new OidcClientInitiatedLogoutSuccessHandler(clients);
        singleLogout.setPostLogoutRedirectUri(settings.signedOutUrl());
        singleLogout.setDefaultTargetUrl("/signed-out?expired");
        return http.authorizeHttpRequests(
                        auth ->
                                auth.dispatcherTypeMatchers(DispatcherType.ERROR)
                                        .permitAll()
                                        .requestMatchers(
                                                "/signed-out",
                                                "/signed-out/all",
                                                "/switch-account",
                                                "/app.css",
                                                "/mark.svg")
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
                                                    && ("/logout".equals(request.getServletPath())
                                                            || "/switch-account"
                                                                    .equals(
                                                                            request
                                                                                    .getServletPath()))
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
                // 三个应用的业务页面都在首页，旧标签页的接口请求不能成为登录后的落点。
                .oauth2Login(
                        login ->
                                login.successHandler(
                                        (request, response, authentication) -> {
                                            request.getSession().removeAttribute(LOGOUT_HINT);
                                            home.onAuthenticationSuccess(
                                                    request, response, authentication);
                                        }))
                .oidcLogout(oidc -> oidc.backChannel(Customizer.withDefaults()))
                .logout(
                        config ->
                                config.logoutSuccessHandler(
                                        (request, response, authentication) -> {
                                            // Spring 已清除本地会话。只有明确选择全部退出时才结束 Keycloak 会话。
                                            if (authentication != null
                                                    && "all"
                                                            .equals(
                                                                    request.getParameter(
                                                                            "scope"))) {
                                                singleLogout.onLogoutSuccess(
                                                        request, response, authentication);
                                                return;
                                            }
                                            if (authentication != null
                                                    && authentication.getPrincipal()
                                                            instanceof OidcUser user) {
                                                // 在新的匿名会话中只保留登出提示，供退出页切换账号时使用。
                                                request.getSession()
                                                        .setAttribute(
                                                                LOGOUT_HINT,
                                                                user.getIdToken().getTokenValue());
                                            }
                                            response.sendRedirect(
                                                    request.getContextPath()
                                                            + (authentication == null
                                                                    ? "/signed-out?expired"
                                                                    : "/signed-out"));
                                        }))
                .build();
    }

    @Configuration(proxyBeanMethods = false)
    @Profile("center")
    static class Center {
        @Bean
        @Order(1)
        SecurityFilterChain centerApi(HttpSecurity http, JwtDecoder decoder) {
            return http.securityMatcher("/internal/**")
                    .authorizeHttpRequests(auth -> auth.anyRequest().authenticated())
                    .sessionManagement(
                            session ->
                                    session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                    .oauth2ResourceServer(oauth -> oauth.jwt(jwt -> jwt.decoder(decoder)))
                    .build();
        }

        @Bean
        JwtDecoder jwtDecoder(Settings settings) {
            var decoder = NimbusJwtDecoder.withJwkSetUri(settings.oidcEndpoint("certs")).build();
            decoder.setJwtValidator(
                    new DelegatingOAuth2TokenValidator<>(
                            JwtValidators.createDefaultWithIssuer(settings.issuer()),
                            jwt ->
                                    jwt.getAudience() != null
                                                    && jwt.getAudience().contains("center")
                                                    && ("erp".equals(jwt.getClaimAsString("azp"))
                                                            || "oa"
                                                                    .equals(
                                                                            jwt.getClaimAsString(
                                                                                    "azp")))
                                            ? OAuth2TokenValidatorResult.success()
                                            : OAuth2TokenValidatorResult.failure(
                                                    new OAuth2Error("invalid_token"))));
            return decoder;
        }
    }
}
