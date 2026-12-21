package demo.keycloak.ch08;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties(DemoApplication.Settings.class)
public class DemoApplication {
    public static void main(String[] args) {
        SpringApplication.run(DemoApplication.class, args);
    }

    @ConfigurationProperties("demo")
    record Settings(
            String appCode,
            String sessionCookie,
            String title,
            String publicUrl,
            String issuer,
            String keycloakUrl,
            String realm,
            String clientSecret,
            String centerUrl) {
        String logoutEndpoint() {
            return issuer + "/protocol/openid-connect/logout";
        }

        String signedOutUrl() {
            return publicUrl + "/signed-out/all";
        }

        String oidcEndpoint(String endpoint) {
            return keycloakUrl + "/realms/" + realm + "/protocol/openid-connect/" + endpoint;
        }
    }
}
