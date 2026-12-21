package com.example.appb.service;

import jakarta.ws.rs.core.Response;

import org.keycloak.admin.client.Keycloak;
import org.keycloak.admin.client.KeycloakBuilder;
import org.keycloak.representations.idm.CredentialRepresentation;
import org.keycloak.representations.idm.UserRepresentation;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.Collections;

@Service
public class KeycloakService {

    @Value("${keycloak.auth-server-url:http://localhost:8080}")
    private String serverUrl;

    @Value("${keycloak.realm:fairy.vip}")
    private String realm;

    @Value("${keycloak.admin-client-id:admin-cli}")
    private String adminClientId;

    @Value("${keycloak.admin-username:}")
    private String adminUsername;

    @Value("${keycloak.admin-password:}")
    private String adminPassword;

    private Keycloak getKeycloakInstance() {
        if (adminUsername.isBlank() || adminPassword.isBlank()) {
            throw new IllegalStateException("管理凭据未配置");
        }
        return KeycloakBuilder.builder()
                .serverUrl(serverUrl)
                .realm("master")
                .username(adminUsername)
                .password(adminPassword)
                .clientId(adminClientId)
                .build();
    }

    public String createKeycloakUser(String username, String email, String password) {
        UserRepresentation user = new UserRepresentation();
        user.setUsername(username);
        user.setEmail(email);
        user.setEnabled(true);
        user.setEmailVerified(false);
        CredentialRepresentation credential = new CredentialRepresentation();
        credential.setTemporary(false);
        credential.setType(CredentialRepresentation.PASSWORD);
        credential.setValue(password);
        user.setCredentials(Collections.singletonList(credential));

        try (Keycloak keycloak = getKeycloakInstance();
                Response response = keycloak.realm(realm).users().create(user)) {
            if (response.getStatus() == 409) {
                throw new org.springframework.dao.DuplicateKeyException("用户名或邮箱已存在");
            }
            return org.keycloak.admin.client.CreatedResponseUtil.getCreatedId(response);
        }
    }

    public boolean isUsernameExists(String username) {
        try (Keycloak keycloak = getKeycloakInstance()) {
            return !keycloak.realm(realm).users().search(username, true).isEmpty();
        }
    }
}
