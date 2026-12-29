package com.example.appb.service;

import com.example.appb.service.registration.RegistrationCoordinator.*;
import jakarta.ws.rs.NotFoundException;
import jakarta.ws.rs.client.Client;
import jakarta.ws.rs.client.ClientBuilder;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.HttpHeaders;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.JsonNode;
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

    @Value("${registration.enabled:true}")
    private boolean registrationEnabled = true;

    @Override public void checkReady() {
        if (!registrationEnabled) throw new IllegalStateException("Registration disabled");
        try (Keycloak kc = getKeycloakInstance()) {
            var settings = kc.realm(realm).toRepresentation();
            if (!Boolean.FALSE.equals(settings.isDuplicateEmailsAllowed())
                    || !Boolean.FALSE.equals(settings.isEditUsernameAllowed())) {
                throw new IllegalStateException("Registration realm policy mismatch");
            }
            // Use the common REST resource rather than version-specific profile DTOs.
            try (Client client = ClientBuilder.newBuilder().connectTimeout(5, TimeUnit.SECONDS)
                    .readTimeout(10, TimeUnit.SECONDS).build();
                 Response response = client.target(serverUrl).path("admin").path("realms")
                         .path(realm).path("users").path("profile").request("application/json")
                         .header(HttpHeaders.AUTHORIZATION, "Bearer " + kc.tokenManager().getAccessTokenString()).get()) {
                if (response.getStatus() != 200) throw new IllegalStateException("Registration profile unavailable");
                JsonNode profile = new ObjectMapper().readTree(response.readEntity(String.class));
                int markers = 0;
                for (JsonNode attribute : profile.path("attributes")) {
                    if (!REGISTRATION_MARKER.equals(attribute.path("name").asText())) continue;
                    markers++;
                    JsonNode permissions = attribute.path("permissions");
                    if (!adminOnly(permissions.path("view")) || !adminOnly(permissions.path("edit"))) {
                        throw new IllegalStateException("Registration marker permissions mismatch");
                    }
                }
                if (markers != 1) throw new IllegalStateException("Registration marker missing or duplicated");
            } catch (java.io.IOException e) {
                throw new IllegalStateException("Registration profile unreadable");
            }
        }
    }

    private static boolean adminOnly(JsonNode roles) {
        return roles.isArray() && roles.size() == 1 && "admin".equals(roles.get(0).asText());
    }

    private Keycloak getKeycloakInstance() {
        if (adminUsername.isBlank() || adminPassword.isBlank()) {
            throw new IllegalStateException("管理凭据未配置");
        }
        // Newer Keycloak servers add fields to admin responses. Keep policy checks explicit.
        JacksonProvider provider = new JacksonProvider();
        provider.setMapper(new ObjectMapper()
                .setSerializationInclusion(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
                .disable(com.fasterxml.jackson.databind.DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES));
        Client client = ClientBuilder.newBuilder()
                .connectTimeout(5, TimeUnit.SECONDS)
                .readTimeout(10, TimeUnit.SECONDS)
                .register(provider)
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
        Keycloak client;
        try {
            client = getKeycloakInstance();
        } catch (RuntimeException preflight) {
            throw new NotDispatched();
        }
        try (Keycloak kc = client) {
            try { kc.tokenManager().getAccessTokenString(); }
            catch (RuntimeException preflight) { throw new NotDispatched(); }
            // Once the POST method is invoked, network and unexpected response errors
            // are ambiguous. Do not retry the call or infer absence from HTTP status.
            try (Response response = kc.realm(realm).users().create(user)) {
            if (response.getStatus() == 409) throw new Conflict();
            if (response.getStatus() != 201) {
                throw new IllegalStateException("Keycloak create HTTP " + response.getStatus());
            }
            String id = CreatedResponseUtil.getCreatedId(response);
            if (id == null || id.isBlank()) throw new IllegalStateException("Missing created ID");
            return id;
            }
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

    @Override public void enable(String id) { enableInternal(id, null); }

    @Override public void enableOwned(RemoteUser expected) { enableInternal(expected.id(), expected); }

    private void enableInternal(String id, RemoteUser expected) {
        try (Keycloak kc = getKeycloakInstance()) {
            var resource = kc.realm(realm).users().get(id);
            // Preserve the profile fields/marker; a managed user profile can require
            // username and email even when changing only the enabled state.
            UserRepresentation existing = resource.toRepresentation();
            if (expected != null) {
                List<String> marker = existing.getAttributes() == null ? null : existing.getAttributes().get(REGISTRATION_MARKER);
                if (!id.equals(existing.getId()) || !expected.username().equalsIgnoreCase(existing.getUsername())
                        || !expected.email().equalsIgnoreCase(existing.getEmail())
                        || marker == null || marker.size() != 1 || !expected.marker().equals(marker.get(0))
                        || !Boolean.FALSE.equals(existing.isEnabled())) {
                    throw new IllegalStateException("Enable ownership changed");
                }
            }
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
