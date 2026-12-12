package demo.keycloak.ch08;

import demo.keycloak.ch08.DemoApplication.Settings;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.config.annotation.web.configurers.oauth2.client.OidcBackChannelLogoutHandler;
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
import org.springframework.security.web.authentication.SavedRequestAwareAuthenticationSuccessHandler;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.security.web.session.HttpSessionEventPublisher;
import org.springframework.web.util.WebUtils;

@Configuration(proxyBeanMethods = false)
class SecurityConfig {
    @Bean
    ClientRegistrationRepository clients(Settings settings) {
        var client = ClientRegistration.withRegistrationId("keycloak")
                .clientId(settings.appCode()).clientSecret(settings.clientSecret())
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
    SecurityFilterChain browserSecurity(HttpSecurity http, ClientRegistrationRepository clients, Settings settings) {
        // localhost 不按端口隔离 Cookie。每个应用只记住自己的主动退出，不保存身份或令牌。
        String reauthCookie = settings.sessionCookie() + "-reauth";
        var onLogin = new SavedRequestAwareAuthenticationSuccessHandler();
        return http.authorizeHttpRequests(auth -> auth
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers("/signed-out", "/app.css", "/mark.svg").permitAll()
                        .anyRequest().authenticated())
                .exceptionHandling(errors -> errors.accessDeniedHandler((request, response, denied) -> {
                    // 会话已结束时，旧页再次退出无需登录。换号后的旧表单仍须拒绝。
                    if (denied instanceof CsrfException && "POST".equals(request.getMethod())
                            && "/logout".equals(request.getServletPath())
                            && SecurityContextHolder.getContext().getAuthentication() == null) {
                        response.sendRedirect(request.getContextPath() + "/signed-out");
                        return;
                    }
                    response.sendError(403);
                }))
                .oauth2Login(login -> login
                        .authorizationEndpoint(endpoint -> endpoint.authorizationRequestResolver(
                                loginRequests(clients, reauthCookie)))
                        .successHandler((request, response, authentication) -> {
                            if (WebUtils.getCookie(request, reauthCookie) != null) {
                                markReauthentication(request, response, reauthCookie, false);
                            }
                            onLogin.onAuthenticationSuccess(request, response, authentication);
                        }))
                // 接收 Keycloak 的后端登出通知。页面退出只清理本应用会话。
                .oidcLogout(oidc -> oidc.backChannel(Customizer.withDefaults()))
                .logout(config -> config.logoutSuccessHandler((request, response, authentication) -> {
                    if (authentication != null) {
                        markReauthentication(request, response, reauthCookie, true);
                    }
                    String path = "true".equals(request.getParameter("switchAccount"))
                            ? "/oauth2/authorization/keycloak?switchAccount=true" : "/signed-out";
                    response.sendRedirect(request.getContextPath() + path);
                }))
                .build();
    }

    private void markReauthentication(HttpServletRequest request, HttpServletResponse response,
                                      String name, boolean required) {
        var cookie = new Cookie(name, required ? "1" : "");
        cookie.setPath("/");
        cookie.setHttpOnly(true);
        cookie.setSecure(request.isSecure());
        cookie.setAttribute("SameSite", "Lax");
        cookie.setMaxAge(required ? -1 : 0);
        response.addCookie(cookie);
    }

    // 首次进入仍支持单点登录。主动退出后即使关闭登录页、重新开标签，也要重新验证。
    private OAuth2AuthorizationRequestResolver loginRequests(ClientRegistrationRepository clients, String cookie) {
        var normal = new DefaultOAuth2AuthorizationRequestResolver(clients);
        var reauthenticate = new DefaultOAuth2AuthorizationRequestResolver(clients);
        reauthenticate.setAuthorizationRequestCustomizer(builder ->
                builder.additionalParameters(params -> params.put("prompt", "login")));
        return new OAuth2AuthorizationRequestResolver() {
            private OAuth2AuthorizationRequestResolver resolver(HttpServletRequest request) {
                return WebUtils.getCookie(request, cookie) != null || "true".equals(request.getParameter("switchAccount"))
                        ? reauthenticate : normal;
            }

            @Override
            public OAuth2AuthorizationRequest resolve(HttpServletRequest request) {
                return resolver(request).resolve(request);
            }

            @Override
            public OAuth2AuthorizationRequest resolve(HttpServletRequest request, String registrationId) {
                return resolver(request).resolve(request, registrationId);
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
                    .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                    .oauth2ResourceServer(oauth -> oauth.jwt(jwt -> jwt.decoder(decoder)))
                    .build();
        }

        @Bean
        JwtDecoder jwtDecoder(Settings settings) {
            var decoder = NimbusJwtDecoder.withJwkSetUri(settings.oidcEndpoint("certs")).build();
            decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                    JwtValidators.createDefaultWithIssuer(settings.issuer()),
                    jwt -> jwt.getAudience() != null && jwt.getAudience().contains("center")
                            && ("erp".equals(jwt.getClaimAsString("azp"))
                            || "oa".equals(jwt.getClaimAsString("azp")))
                            ? OAuth2TokenValidatorResult.success()
                            : OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token"))));
            return decoder;
        }
    }
}
