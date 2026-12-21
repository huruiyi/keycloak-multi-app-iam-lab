package com.example.appb;

import com.example.appb.dto.RegistrationRequest;
import com.example.appb.service.KeycloakService;
import com.example.appb.service.UserAssociationService;
import com.example.appb.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:postgresql://127.0.0.1:${SSO_TEST_PORT}/db2",
        "spring.datasource.username=postgres", "spring.datasource.password=test",
        "spring.security.oauth2.client.registration.keycloak.client-secret=test"
})
@Transactional
class PostgresIT {
    @MockitoBean KeycloakService keycloak;
    @MockitoBean ClientRegistrationRepository clients;

    @Test
    void registerAndReadBack(@Autowired UserService service, @Autowired UserAssociationService users) {
        var request = new RegistrationRequest("tester", "test@example.org", "private", "private");
        when(keycloak.createKeycloakUser("tester", "test@example.org", "private")).thenReturn("upstream");
        service.register(request);
        var saved = users.findUserByKeycloakId("upstream");
        assertNotNull(saved.getId());
        assertEquals(saved.getId(), users.findUserByUsername("tester").getId());
        assertTrue(new BCryptPasswordEncoder().matches("private", saved.getPassword()));
        assertThrows(DuplicateKeyException.class, () -> service.register(request));
        verify(keycloak, times(1)).createKeycloakUser(any(), any(), any());
    }
}
