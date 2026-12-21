package demo.keycloak.ch06;

import demo.keycloak.ch06.DemoApplication.Settings;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletRequest;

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
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.DefaultOAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.security.web.session.HttpSessionEventPublisher;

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
                                                        request.getContextPath() + "/signed-out");
                                                return;
                                            }
                                            response.sendError(403);
                                        }))
                .oauth2Login(
                        login ->
                                login.authorizationEndpoint(
                                        endpoint ->
                                                endpoint.authorizationRequestResolver(
                                                        loginRequests(clients))))
                // 仅接收权限中心撤销会话的通知。用户点击退出时只清理本应用会话。
                .oidcLogout(oidc -> oidc.backChannel(Customizer.withDefaults()))
                .logout(
                        config ->
                                config.logoutSuccessHandler(
                                        (request, response, authentication) -> {
                                            String path =
                                                    "true"
                                                                    .equals(
                                                                            request.getParameter(
                                                                                    "switchAccount"))
                                                            ? "/oauth2/authorization/keycloak?switchAccount=true"
                                                            : "/signed-out";
                                            response.sendRedirect(request.getContextPath() + path);
                                        }))
                .build();
    }

    // 普通登录沿用 SSO，只有主动切换账号才要求 Keycloak 重新显示登录表单。
    private OAuth2AuthorizationRequestResolver loginRequests(ClientRegistrationRepository clients) {
        var normal = new DefaultOAuth2AuthorizationRequestResolver(clients);
        var switchAccount = new DefaultOAuth2AuthorizationRequestResolver(clients);
        switchAccount.setAuthorizationRequestCustomizer(
                builder -> builder.additionalParameters(params -> params.put("prompt", "login")));
        return new OAuth2AuthorizationRequestResolver() {
            @Override
            public OAuth2AuthorizationRequest resolve(HttpServletRequest request) {
                return "true".equals(request.getParameter("switchAccount"))
                        ? switchAccount.resolve(request)
                        : normal.resolve(request);
            }

            @Override
            public OAuth2AuthorizationRequest resolve(
                    HttpServletRequest request, String registrationId) {
                return normal.resolve(request, registrationId);
            }
        };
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
                                                    && ("app-a".equals(jwt.getClaimAsString("azp"))
                                                            || "app-b"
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
