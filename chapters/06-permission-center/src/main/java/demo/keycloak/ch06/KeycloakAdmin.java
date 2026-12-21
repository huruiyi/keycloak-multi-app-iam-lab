package demo.keycloak.ch06;

import demo.keycloak.ch06.DemoApplication.Settings;

import org.springframework.context.annotation.Profile;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.net.URI;
import java.util.Map;

@Component
@Profile("center")
class KeycloakAdmin {
    private final Settings settings;
    private final RestClient client;
    private final String users;

    KeycloakAdmin(Settings settings) {
        this.settings = settings;
        this.client = CenterClient.httpClient(settings.keycloakUrl());
        this.users = "/admin/realms/" + settings.realm() + "/users";
    }

    String create(String username, String lastName, String email) {
        try {
            URI location =
                    client.post()
                            .uri(users)
                            .headers(headers -> headers.setBearerAuth(token()))
                            .body(
                                    Map.of(
                                            "username",
                                            username,
                                            "firstName",
                                            "账号",
                                            "lastName",
                                            lastName,
                                            "email",
                                            email,
                                            "enabled",
                                            false))
                            .retrieve()
                            .toBodilessEntity()
                            .getHeaders()
                            .getLocation();
            if (location == null) {
                throw new BusinessException(BusinessException.Kind.UPSTREAM, "Keycloak 未返回用户标识");
            }
            String path = location.getPath();
            return path.substring(path.lastIndexOf('/') + 1);
        } catch (RestClientResponseException error) {
            if (error.getStatusCode().value() == 409) {
                throw new BusinessException(BusinessException.Kind.CONFLICT, "Keycloak 用户名或邮箱已存在");
            }
            throw failed(error);
        } catch (RestClientException error) {
            throw failed(error);
        }
    }

    void update(String subject, Map<String, ?> fields) {
        put("/{subject}", subject, fields);
    }

    void resetPassword(String subject, String password) {
        put(
                "/{subject}/reset-password",
                subject,
                Map.of("type", "password", "value", password, "temporary", true));
    }

    void logout(String subject) {
        try {
            client.post()
                    .uri(users + "/{subject}/logout", subject)
                    .headers(headers -> headers.setBearerAuth(token()))
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientException error) {
            throw failed(error);
        }
    }

    void removeUnprovisioned(String subject) {
        try {
            client.delete()
                    .uri(users + "/{subject}", subject)
                    .headers(headers -> headers.setBearerAuth(token()))
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientException error) {
            throw failed(error);
        }
    }

    private void put(String path, String subject, Map<String, ?> fields) {
        try {
            client.put()
                    .uri(users + path, subject)
                    .headers(headers -> headers.setBearerAuth(token()))
                    .body(fields)
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientException error) {
            throw failed(error);
        }
    }

    private String token() {
        var form = new LinkedMultiValueMap<String, String>();
        form.add("grant_type", "client_credentials");
        form.add("scope", "kc-admin-api");
        var response =
                client.post()
                        .uri(settings.oidcEndpoint("token"))
                        .headers(
                                headers ->
                                        headers.setBasicAuth(
                                                "lifecycle-admin", settings.adminSecret()))
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .body(form)
                        .retrieve()
                        .body(Map.class);
        if (response == null || !(response.get("access_token") instanceof String accessToken)) {
            throw new BusinessException(BusinessException.Kind.UPSTREAM, "Keycloak 管理凭据请求失败");
        }
        return accessToken;
    }

    private BusinessException failed(RestClientException error) {
        return new BusinessException(BusinessException.Kind.UPSTREAM, "Keycloak 管理操作失败，请重试", error);
    }
}
