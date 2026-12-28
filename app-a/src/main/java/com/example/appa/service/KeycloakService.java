package com.example.appa.service;

import com.example.appa.service.registration.RegistrationCoordinator.*;
import jakarta.ws.rs.NotFoundException;
import jakarta.ws.rs.client.Client;
import jakarta.ws.rs.client.ClientBuilder;
import jakarta.ws.rs.core.Response;
import org.keycloak.admin.client.CreatedResponseUtil;
import org.keycloak.admin.client.Keycloak;
import org.keycloak.admin.client.JacksonProvider;
import org.keycloak.admin.client.KeycloakBuilder;
import org.keycloak.admin.client.resource.UsersResource;
import org.keycloak.representations.idm.CredentialRepresentation;
import org.keycloak.representations.idm.UserRepresentation;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

@Service
public class KeycloakService implements Remote {
    // Must be admin-only (never writable by end users, mappers or client-provided input).
    public static final String REGISTRATION_MARKER = "ssoRegistrationAttempt";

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
        Client client = ClientBuilder.newBuilder()
                .connectTimeout(5, TimeUnit.SECONDS)
                .readTimeout(10, TimeUnit.SECONDS)
                .register(JacksonProvider.class)
                .build();
        try {
            return KeycloakBuilder.builder().serverUrl(serverUrl).realm("master")
                    .username(adminUsername).password(adminPassword).clientId(adminClientId)
                    .resteasyClient(client).build();
        } catch (RuntimeException e) {
            client.close();
            throw e;
        }
    }

    @Override public String target() { return serverUrl + "|" + realm; }

    @Override
    public String createDisabled(Attempt attempt, String password) {
        UserRepresentation user = new UserRepresentation();
        user.setUsername(attempt.username());
        user.setEmail(attempt.email());
        user.setEnabled(false);
        user.setEmailVerified(false);
        user.setAttributes(Map.of(REGISTRATION_MARKER, List.of(attempt.marker())));
        CredentialRepresentation credential = new CredentialRepresentation();
        credential.setType(CredentialRepresentation.PASSWORD);
        credential.setTemporary(false);
        credential.setValue(password);
        user.setCredentials(List.of(credential));
        // Single POST: no enabled account without a password, no second resetPassword call.
        try (Keycloak kc = getKeycloakInstance();
             Response response = kc.realm(realm).users().create(user)) {
            if (response.getStatus() == 409) throw new Conflict();
            if (response.getStatus() != 201) {
                throw new IllegalStateException("Keycloak create HTTP " + response.getStatus());
            }
            String id = CreatedResponseUtil.getCreatedId(response);
            if (id == null || id.isBlank()) throw new IllegalStateException("Missing created ID");
            return id;
        }
    }

    @Override
    public List<RemoteUser> findExact(String username) {
        try (Keycloak kc = getKeycloakInstance()) {
            UsersResource users = kc.realm(realm).users();
            List<RemoteUser> result = new ArrayList<>();
            for (UserRepresentation candidate : users.search(username, true)) {
                if (username.equalsIgnoreCase(candidate.getUsername())) {
                    RemoteUser full = read(users, candidate.getId());
                    if (full != null) result.add(full);
                }
            }
            return result;
        }
    }

    @Override public RemoteUser get(String id) {
        try (Keycloak kc = getKeycloakInstance()) {
            return read(kc.realm(realm).users(), id);
        }
    }

    private RemoteUser read(UsersResource users, String id) {
        try {
            UserRepresentation u = users.get(id).toRepresentation();
            List<String> marker = u.getAttributes() == null ? null : u.getAttributes().get(REGISTRATION_MARKER);
            return new RemoteUser(u.getId(), u.getUsername(), u.getEmail(),
                    marker != null && marker.size() == 1 ? marker.get(0) : null, u.isEnabled());
        } catch (NotFoundException missing) {
            return null;
        }
    }

    @Override public void delete(String id) {
        try (Keycloak kc = getKeycloakInstance()) {
            try {
                kc.realm(realm).users().get(id).remove();
            } catch (NotFoundException alreadyDeleted) {
                // Idempotent for a previously verified and recorded ID only.
            }
        }
    }

    @Override public void enable(String id) {
        try (Keycloak kc = getKeycloakInstance()) {
            var resource = kc.realm(realm).users().get(id);
            // Preserve the profile fields/marker; a managed user profile can require
            // username and email even when changing only the enabled state.
            UserRepresentation existing = resource.toRepresentation();
            UserRepresentation update = new UserRepresentation();
            update.setUsername(existing.getUsername());
            update.setEmail(existing.getEmail());
            update.setFirstName(existing.getFirstName());
            update.setLastName(existing.getLastName());
            update.setAttributes(existing.getAttributes());
            update.setEnabled(true);
            resource.update(update);
        }
    }

    public boolean isUsernameExists(String username) {
        return !findExact(username).isEmpty();
    }
}
