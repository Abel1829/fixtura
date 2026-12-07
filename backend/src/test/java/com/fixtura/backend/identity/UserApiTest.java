package com.fixtura.backend.identity;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// These tests check who may do what: an organizer creates referees and team managers,
// and everybody else is refused. Each test is rolled back, so no users are left behind.
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class UserApiTest {

    private static final String PASSWORD = "secret-password";

    @Autowired
    private MockMvc mvc;

    @Test
    void letsAnOrganizerCreateAReferee() throws Exception {
        Session anna = organizer("anna@example.com");

        createUser(anna.token(), "marco@example.com", "Marco", "REFEREE")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("marco@example.com"))
                .andExpect(jsonPath("$.role").value("REFEREE"))
                .andExpect(jsonPath("$.organizerId").value(anna.id()))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    @Test
    void letsAnOrganizerCreateATeamManager() throws Exception {
        Session anna = organizer("anna@example.com");

        createUser(anna.token(), "sara@example.com", "Sara", "team_manager")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("TEAM_MANAGER"));
    }

    @Test
    void refusesToCreateAnotherOrganizer() throws Exception {
        Session anna = organizer("anna@example.com");

        createUser(anna.token(), "luca@example.com", "Luca", "ORGANIZER")
                .andExpect(status().isBadRequest());
    }

    @Test
    void refusesARoleThatDoesNotExist() throws Exception {
        Session anna = organizer("anna@example.com");

        createUser(anna.token(), "marco@example.com", "Marco", "GOALKEEPER")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("The role is not valid"));
    }

    @Test
    void refusesARequestWithoutAToken() throws Exception {
        createUser(null, "marco@example.com", "Marco", "REFEREE")
                .andExpect(status().isUnauthorized());
    }

    @Test
    void forbidsAReferee() throws Exception {
        Session anna = organizer("anna@example.com");
        createUser(anna.token(), "marco@example.com", "Marco", "REFEREE").andExpect(status().isCreated());
        String refereeToken = login("marco@example.com");

        createUser(refereeToken, "sara@example.com", "Sara", "TEAM_MANAGER")
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/users").header("Authorization", "Bearer " + refereeToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void forbidsATeamManager() throws Exception {
        Session anna = organizer("anna@example.com");
        createUser(anna.token(), "sara@example.com", "Sara", "TEAM_MANAGER").andExpect(status().isCreated());
        String managerToken = login("sara@example.com");

        createUser(managerToken, "marco@example.com", "Marco", "REFEREE")
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/users").header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void showsAnOrganizerOnlyTheirOwnUsers() throws Exception {
        Session anna = organizer("anna@example.com");
        Session luca = organizer("luca@example.com");
        createUser(anna.token(), "marco@example.com", "Marco", "REFEREE").andExpect(status().isCreated());
        createUser(luca.token(), "sara@example.com", "Sara", "TEAM_MANAGER").andExpect(status().isCreated());

        mvc.perform(get("/api/users").header("Authorization", "Bearer " + anna.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].email").value("marco@example.com"));
    }

    @Test
    void letsACreatedRefereeLogInAndShowsTheirOrganizer() throws Exception {
        Session anna = organizer("anna@example.com");
        createUser(anna.token(), "marco@example.com", "Marco", "REFEREE").andExpect(status().isCreated());
        String refereeToken = login("marco@example.com");

        mvc.perform(get("/api/me").header("Authorization", "Bearer " + refereeToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("REFEREE"))
                .andExpect(jsonPath("$.organizerId").value(anna.id()));
    }

    private record Session(long id, String token) {
    }

    private Session organizer(String email) throws Exception {
        String registered = mvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "%s", "password": "%s", "displayName": "Organizer"}
                                """.formatted(email, PASSWORD)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Number id = JsonPath.read(registered, "$.id");
        return new Session(id.longValue(), login(email));
    }

    private String login(String email) throws Exception {
        String body = mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "%s", "password": "%s"}
                                """.formatted(email, PASSWORD)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.token");
    }

    // A null token means that the request is sent without any token.
    private ResultActions createUser(String token, String email, String displayName, String role) throws Exception {
        var request = post("/api/users")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email": "%s", "password": "%s", "displayName": "%s", "role": "%s"}
                        """.formatted(email, PASSWORD, displayName, role));
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        return mvc.perform(request);
    }
}
