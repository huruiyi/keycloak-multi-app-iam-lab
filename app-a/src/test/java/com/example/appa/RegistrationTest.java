package com.example.appa;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;

import com.example.appa.controller.UserController;
import com.example.appa.dto.RegistrationRequest;
import com.example.appa.service.KeycloakService;
import com.example.appa.service.UserService;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class RegistrationTest {
    @Test
    void registrationOnlyBindsFormFieldsAndNeverFlashesPasswords() throws Exception {
        var service = mock(UserService.class);
        var mvc =
                MockMvcBuilders.standaloneSetup(
                                new UserController(service, mock(KeycloakService.class)))
                        .build();
        mvc.perform(post("/users/register").param("username", "demo").param("password", "private"))
                .andExpect(redirectedUrl("/users/register"));
        verifyNoInteractions(service);
        var result =
                mvc.perform(
                                post("/users/register")
                                        .param("username", "demo")
                                        .param("email", "a@example.org")
                                        .param("password", "private")
                                        .param("confirmPassword", "private")
                                        .param("id", "42")
                                        .param("keycloakUserId", "fake"))
                        .andExpect(redirectedUrl("/users/registration-success"))
                        .andReturn();
        verify(service)
                .register(new RegistrationRequest("demo", "a@example.org", "private", "private"));
        assertEquals(
                java.util.Set.of("username", "registrationSuccess"), result.getFlashMap().keySet());
    }
}
