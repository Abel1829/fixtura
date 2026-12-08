package com.fixtura.backend.teams;

import com.fixtura.backend.support.Accounts;
import com.fixtura.backend.support.Accounts.Session;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class TeamApiTest {

    @Autowired
    private MockMvc mvc;

    private Accounts accounts;

    @BeforeEach
    void createHelper() {
        accounts = new Accounts(mvc);
    }

    @Test
    void letsAnOrganizerCreateReadChangeAndDeleteATeam() throws Exception {
        Session anna = accounts.organizer("anna@example.com");

        String created = send(post("/api/teams"), anna, teamJson("Red Lions", null))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Red Lions"))
                .andReturn().getResponse().getContentAsString();
        Number id = JsonPath.read(created, "$.id");

        send(get("/api/teams/" + id), anna, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Red Lions"));
        send(put("/api/teams/" + id), anna, teamJson("Red Lions FC", null))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Red Lions FC"));
        send(get("/api/teams"), anna, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
        send(delete("/api/teams/" + id), anna, null).andExpect(status().isNoContent());
        send(get("/api/teams/" + id), anna, null).andExpect(status().isNotFound());
    }

    @Test
    void letsATeamManagerSeeTheTeamTheyManage() throws Exception {
        Session anna = accounts.organizer("anna@example.com");
        Session sara = accounts.teamManager(anna, "sara@example.com");

        send(post("/api/teams"), anna, teamJson("Red Lions", sara.id()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.managerId").value(sara.id()));

        send(get("/api/teams/mine"), sara, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Red Lions"));
    }

    @Test
    void answersWith404ToATeamManagerWhoManagesNoTeam() throws Exception {
        Session anna = accounts.organizer("anna@example.com");
        Session sara = accounts.teamManager(anna, "sara@example.com");

        send(get("/api/teams/mine"), sara, null).andExpect(status().isNotFound());
    }

    @Test
    void refusesATeamManagerOfAnotherOrganizer() throws Exception {
        Session anna = accounts.organizer("anna@example.com");
        Session luca = accounts.organizer("luca@example.com");
        Session paola = accounts.teamManager(luca, "paola@example.com");

        send(post("/api/teams"), anna, teamJson("Red Lions", paola.id()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void refusesARefereeAsTheManagerOfATeam() throws Exception {
        Session anna = accounts.organizer("anna@example.com");
        Session marco = accounts.referee(anna, "marco@example.com");

        send(post("/api/teams"), anna, teamJson("Red Lions", marco.id()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void refusesOneManagerForTwoTeams() throws Exception {
        Session anna = accounts.organizer("anna@example.com");
        Session sara = accounts.teamManager(anna, "sara@example.com");
        send(post("/api/teams"), anna, teamJson("Red Lions", sara.id())).andExpect(status().isCreated());

        send(post("/api/teams"), anna, teamJson("Blue Wolves", sara.id()))
                .andExpect(status().isConflict());
    }

    @Test
    void answersWith400ForAnEmptyNameAnd409ForADuplicate() throws Exception {
        Session anna = accounts.organizer("anna@example.com");

        send(post("/api/teams"), anna, teamJson("  ", null))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("The name must not be empty"));

        send(post("/api/teams"), anna, teamJson("Red Lions", null)).andExpect(status().isCreated());
        send(post("/api/teams"), anna, teamJson("red lions", null)).andExpect(status().isConflict());
    }

    @Test
    void refusesARequestWithoutAToken() throws Exception {
        send(get("/api/teams"), null, null).andExpect(status().isUnauthorized());
        send(get("/api/teams/mine"), null, null).andExpect(status().isUnauthorized());
    }

    @Test
    void forbidsARefereeOnEveryTeamAddress() throws Exception {
        Session anna = accounts.organizer("anna@example.com");
        Session marco = accounts.referee(anna, "marco@example.com");

        send(get("/api/teams"), marco, null).andExpect(status().isForbidden());
        send(post("/api/teams"), marco, teamJson("Red Lions", null)).andExpect(status().isForbidden());
        send(get("/api/teams/mine"), marco, null).andExpect(status().isForbidden());
    }

    @Test
    void forbidsATeamManagerOnTheAddressesOfTheOrganizer() throws Exception {
        Session anna = accounts.organizer("anna@example.com");
        Session sara = accounts.teamManager(anna, "sara@example.com");

        send(get("/api/teams"), sara, null).andExpect(status().isForbidden());
        send(post("/api/teams"), sara, teamJson("Red Lions", null)).andExpect(status().isForbidden());
        send(delete("/api/teams/1"), sara, null).andExpect(status().isForbidden());
    }

    @Test
    void forbidsAnOrganizerOnTheAddressOfTheTeamManager() throws Exception {
        Session anna = accounts.organizer("anna@example.com");

        send(get("/api/teams/mine"), anna, null).andExpect(status().isForbidden());
    }

    @Test
    void showsAnotherOrganizerNothingAboutTheTeamsOfAnna() throws Exception {
        Session anna = accounts.organizer("anna@example.com");
        Session luca = accounts.organizer("luca@example.com");
        String created = send(post("/api/teams"), anna, teamJson("Red Lions", null))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Number id = JsonPath.read(created, "$.id");

        send(get("/api/teams/" + id), luca, null).andExpect(status().isNotFound());
        send(put("/api/teams/" + id), luca, teamJson("Stolen", null)).andExpect(status().isNotFound());
        send(delete("/api/teams/" + id), luca, null).andExpect(status().isNotFound());
        send(get("/api/teams"), luca, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    // A null session sends the request without a token, and a null body sends no body.
    private ResultActions send(MockHttpServletRequestBuilder request, Session session, String body)
            throws Exception {
        if (session != null) {
            request.header("Authorization", session.bearer());
        }
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        return mvc.perform(request);
    }

    private String teamJson(String name, Long managerId) {
        return """
                {"name": "%s", "managerId": %s}
                """.formatted(name, managerId);
    }
}
