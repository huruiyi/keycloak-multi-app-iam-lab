package com.example.appb;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;

import com.example.appb.controller.UserController;
import com.example.appb.dto.RegistrationRequest;
import com.example.appb.service.KeycloakService;
import com.example.appb.service.UserService;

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
        var key=java.util.UUID.randomUUID();
        var session=new org.springframework.mock.web.MockHttpSession();
        session.setAttribute("registration.keys",java.util.Set.of(key));
        mvc.perform(post("/users/register").session(session).param("registrationKey",key.toString()).param("username", "demo").param("password", "private"))
                .andExpect(redirectedUrl("/users/register"));
        verifyNoInteractions(service);
        var result =
                mvc.perform(
                                post("/users/register").session(session).param("registrationKey",key.toString())
                                        .param("username", "demo")
                                        .param("email", "a@example.org")
                                        .param("password", "private")
                                        .param("confirmPassword", "private")
                                        .param("id", "42")
                                        .param("keycloakUserId", "fake"))
                        .andExpect(redirectedUrl("/users/registration-success"))
                        .andReturn();
        verify(service)
                .register(new RegistrationRequest("demo", "a@example.org", "private", "private"),key);
        assertEquals(
                java.util.Set.of("username", "registrationSuccess"), result.getFlashMap().keySet());
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/users/register/status")
                        .param("key",key.toString()))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isNotFound());
    }
}
