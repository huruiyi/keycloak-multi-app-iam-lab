package demo.keycloak.ch07;

import demo.keycloak.ch07.DemoApplication.Settings;

import jakarta.servlet.DispatcherType;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.CsrfException;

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
                        .scope(
                                settings.realm().equals("partners")
                                        ? new String[] {
                                            "openid", "profile", "email", "organization"
                                        }
                                        : new String[] {"openid", "profile", "email"})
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
    SecurityFilterChain browserSecurity(HttpSecurity http) {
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
                .oauth2Login(Customizer.withDefaults())
                .logout(config -> config.logoutSuccessUrl("/signed-out"))
                .build();
    }
}
