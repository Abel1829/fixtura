package com.fixtura.backend.support;

import com.jayway.jsonpath.JsonPath;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// A helper for the API tests. It creates users through the real endpoints and logs them in,
// so a test can start with "an organizer, a referee and a team manager" in a few lines.
public class Accounts {

    public static final String PASSWORD = "secret-password";

    public record Session(long id, String token) {

        public String bearer() {
            return "Bearer " + token;
        }
    }

    private final MockMvc mvc;

    public Accounts(MockMvc mvc) {
        this.mvc = mvc;
    }

    public Session organizer(String email) throws Exception {
        String body = mvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "%s", "password": "%s", "displayName": "Organizer"}
                                """.formatted(email, PASSWORD)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return new Session(idOf(body), login(email));
    }

    public Session referee(Session organizer, String email) throws Exception {
        return createUser(organizer, email, "REFEREE");
    }

    public Session teamManager(Session organizer, String email) throws Exception {
        return createUser(organizer, email, "TEAM_MANAGER");
    }

    private Session createUser(Session organizer, String email, String role) throws Exception {
        String body = mvc.perform(post("/api/users")
                        .header("Authorization", organizer.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "%s", "password": "%s", "displayName": "User", "role": "%s"}
                                """.formatted(email, PASSWORD, role)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return new Session(idOf(body), login(email));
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

    private long idOf(String body) {
        Number id = JsonPath.read(body, "$.id");
        return id.longValue();
    }
}
