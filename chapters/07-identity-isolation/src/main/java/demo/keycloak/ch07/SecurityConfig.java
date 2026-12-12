package demo.keycloak.ch07;

import demo.keycloak.ch07.DemoApplication.Settings;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.web.SecurityFilterChain;

@Configuration(proxyBeanMethods = false)
class SecurityConfig {
    @Bean
    ClientRegistrationRepository clients(Settings settings) {
        var client = ClientRegistration.withRegistrationId("keycloak")
                .clientId(settings.appCode()).clientSecret(settings.clientSecret())
                .clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC)
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .redirectUri(settings.publicUrl() + "/login/oauth2/code/{registrationId}")
                .scope(settings.realm().equals("partners")
                        ? new String[]{"openid", "profile", "email", "organization"}
                        : new String[]{"openid", "profile", "email"})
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
        return http.authorizeHttpRequests(auth -> auth
                        .requestMatchers("/signed-out", "/app.css").permitAll()
                        .anyRequest().authenticated())
                .oauth2Login(Customizer.withDefaults())
                .logout(config -> config.logoutSuccessUrl("/signed-out"))
                .build();
    }
}
