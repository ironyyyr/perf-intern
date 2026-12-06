package ru.interns.creditservice.backend.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;
import ru.interns.creditservice.backend.service.AuthenticatedUser;
import ru.interns.creditservice.backend.service.AuthService;

import java.util.UUID;

import static org.mockito.Mockito.when;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AuthController.class)
class AuthControllerTests {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private AuthService authService;

    @Test
    void returnsOkWhenCredentialsAreValid() throws Exception {
        when(authService.authenticate("ivanov", "ivan123")).thenReturn(true);
        when(authService.getAuthenticatedUser("ivanov")).thenReturn(new AuthenticatedUser(
                "ivanov",
                UUID.fromString("11111111-1111-1111-1111-111111111111"),
                "Иванов Иван Иванович"
        ));

        mockMvc.perform(post("/login")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "ivanov",
                                  "password": "ivan123"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("ivanov"))
                .andExpect(jsonPath("$.customerUuid").value("11111111-1111-1111-1111-111111111111"))
                .andExpect(jsonPath("$.customerName").value("Иванов Иван Иванович"))
                .andExpect(jsonPath("$.message").value("Login successful"));
    }

    @Test
    void returnsUnauthorizedWhenCredentialsAreInvalid() throws Exception {
        when(authService.authenticate("ivanov", "wrong")).thenReturn(false);

        mockMvc.perform(post("/login")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "ivanov",
                                  "password": "wrong"
                                }
                                """))
                .andExpect(status().isUnauthorized());
    }
}
