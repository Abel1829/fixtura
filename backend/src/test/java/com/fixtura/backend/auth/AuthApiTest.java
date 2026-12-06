package com.fixtura.backend.auth;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// These tests send real HTTP requests through the whole application, including the security filters.
// Each test runs in a transaction that is rolled back, so no users are left in the database.
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AuthApiTest {

    private static final String PASSWORD = "secret-password";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JwtDecoder jwtDecoder;

    @Test
    void registersAnOrganizerAndNeverShowsThePassword() throws Exception {
        register("Anna@Example.com", PASSWORD, "Anna")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("anna@example.com"))
                .andExpect(jsonPath("$.role").value("ORGANIZER"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void refusesToRegisterTheSameEmailTwice() throws Exception {
        register("anna@example.com", PASSWORD, "Anna").andExpect(status().isCreated());

        register("ANNA@example.com", PASSWORD, "Anna").andExpect(status().isConflict());
    }

    @Test
    void refusesToRegisterWithAShortPassword() throws Exception {
        register("anna@example.com", "short", "Anna")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("The password must have at least 8 characters"));
    }

    @Test
    void givesATokenWithTheRoleAndTheUserIdAfterALogin() throws Exception {
        String body = register("anna@example.com", PASSWORD, "Anna")
                .andReturn().getResponse().getContentAsString();
        Number id = JsonPath.read(body, "$.id");

        String token = loginAndGetToken("anna@example.com", PASSWORD);

        Jwt jwt = jwtDecoder.decode(token);
        assertThat(jwt.getSubject()).isEqualTo(String.valueOf(id.longValue()));
        assertThat(jwt.getClaimAsString("role")).isEqualTo("ORGANIZER");
        assertThat(jwt.getClaimAsString("email")).isEqualTo("anna@example.com");
        assertThat(jwt.getExpiresAt()).isAfter(jwt.getIssuedAt());
    }

    @Test
    void refusesALoginWithAWrongPassword() throws Exception {
        register("anna@example.com", PASSWORD, "Anna");

        login("anna@example.com", "wrong-password")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.token").doesNotExist());
    }

    @Test
    void answersAnUnknownEmailExactlyLikeAWrongPassword() throws Exception {
        register("anna@example.com", PASSWORD, "Anna");

        String wrongPassword = login("anna@example.com", "wrong-password")
                .andReturn().getResponse().getContentAsString();
        String unknownEmail = login("nobody@example.com", PASSWORD)
                .andReturn().getResponse().getContentAsString();

        assertThat(unknownEmail).isEqualTo(wrongPassword);
    }

    @Test
    void keepsTheHealthCheckOpen() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }

    @Test
    void refusesARequestWithoutATokenToAProtectedAddress() throws Exception {
        mvc.perform(get("/api/me")).andExpect(status().isUnauthorized());
    }

    @Test
    void refusesARequestWithATokenThatIsNotValid() throws Exception {
        mvc.perform(get("/api/me").header("Authorization", "Bearer not-a-real-token"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void showsWhoIsLoggedInWhenTheTokenIsValid() throws Exception {
        register("anna@example.com", PASSWORD, "Anna");
        String token = loginAndGetToken("anna@example.com", PASSWORD);

        mvc.perform(get("/api/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("anna@example.com"))
                .andExpect(jsonPath("$.displayName").value("Anna"))
                .andExpect(jsonPath("$.role").value("ORGANIZER"));
    }

    private ResultActions register(String email, String password, String displayName) throws Exception {
        String json = """
                {"email": "%s", "password": "%s", "displayName": "%s"}
                """.formatted(email, password, displayName);
        return mvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json));
    }

    private ResultActions login(String email, String password) throws Exception {
        String json = """
                {"email": "%s", "password": "%s"}
                """.formatted(email, password);
        return mvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json));
    }

    private String loginAndGetToken(String email, String password) throws Exception {
        String body = login(email, password)
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.token");
    }
}
