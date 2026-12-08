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
class PlayerApiTest {

    @Autowired
    private MockMvc mvc;

    private Accounts accounts;

    @BeforeEach
    void createHelper() {
        accounts = new Accounts(mvc);
    }

    @Test
    void letsAnOrganizerAddReadChangeAndDeleteAPlayer() throws Exception {
        Session anna = accounts.organizer("anna@example.com");
        long team = createTeam(anna, "Red Lions", null);

        String created = send(post(playersOf(team)), anna, playerJson("Marco Rossi", 9))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.fullName").value("Marco Rossi"))
                .andExpect(jsonPath("$.shirtNumber").value(9))
                .andExpect(jsonPath("$.teamId").value(team))
                .andReturn().getResponse().getContentAsString();
        Number playerId = JsonPath.read(created, "$.id");

        send(get(playersOf(team)), anna, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
        send(put(playersOf(team) + "/" + playerId), anna, playerJson("Marco Verdi", 10))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Marco Verdi"))
                .andExpect(jsonPath("$.shirtNumber").value(10));
        send(delete(playersOf(team) + "/" + playerId), anna, null).andExpect(status().isNoContent());
        send(get(playersOf(team)), anna, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void letsATeamManagerManageThePlayersOfTheirOwnTeam() throws Exception {
        Session anna = accounts.organizer("anna@example.com");
        Session sara = accounts.teamManager(anna, "sara@example.com");
        long team = createTeam(anna, "Red Lions", sara.id());

        send(post(playersOf(team)), sara, playerJson("Marco Rossi", 9)).andExpect(status().isCreated());
        send(get(playersOf(team)), sara, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].fullName").value("Marco Rossi"));
    }

    @Test
    void showsATeamManagerNothingAboutAnotherTeam() throws Exception {
        Session anna = accounts.organizer("anna@example.com");
        Session sara = accounts.teamManager(anna, "sara@example.com");
        Session paola = accounts.teamManager(anna, "paola@example.com");
        createTeam(anna, "Red Lions", sara.id());
        long blueWolves = createTeam(anna, "Blue Wolves", paola.id());

        send(post(playersOf(blueWolves)), sara, playerJson("Marco Rossi", 9)).andExpect(status().isNotFound());
        send(get(playersOf(blueWolves)), sara, null).andExpect(status().isNotFound());
    }

    @Test
    void showsATeamManagerNothingAboutATeamWithoutManager() throws Exception {
        Session anna = accounts.organizer("anna@example.com");
        Session sara = accounts.teamManager(anna, "sara@example.com");
        long team = createTeam(anna, "Red Lions", null);

        send(get(playersOf(team)), sara, null).andExpect(status().isNotFound());
    }

    @Test
    void showsAnotherOrganizerNothingAboutTheTeamOfAnna() throws Exception {
        Session anna = accounts.organizer("anna@example.com");
        Session luca = accounts.organizer("luca@example.com");
        long team = createTeam(anna, "Red Lions", null);

        send(get(playersOf(team)), luca, null).andExpect(status().isNotFound());
        send(post(playersOf(team)), luca, playerJson("Marco Rossi", 9)).andExpect(status().isNotFound());
    }

    @Test
    void forbidsARefereeAndRefusesARequestWithoutAToken() throws Exception {
        Session anna = accounts.organizer("anna@example.com");
        Session marco = accounts.referee(anna, "marco@example.com");
        long team = createTeam(anna, "Red Lions", null);

        send(get(playersOf(team)), marco, null).andExpect(status().isForbidden());
        send(post(playersOf(team)), marco, playerJson("Marco Rossi", 9)).andExpect(status().isForbidden());
        send(get(playersOf(team)), null, null).andExpect(status().isUnauthorized());
    }

    @Test
    void answersWith409ForADuplicateShirtNumberAnd400ForABadOne() throws Exception {
        Session anna = accounts.organizer("anna@example.com");
        long team = createTeam(anna, "Red Lions", null);
        send(post(playersOf(team)), anna, playerJson("Marco Rossi", 9)).andExpect(status().isCreated());

        send(post(playersOf(team)), anna, playerJson("Luigi Bianchi", 9)).andExpect(status().isConflict());
        send(post(playersOf(team)), anna, playerJson("Luigi Bianchi", 0)).andExpect(status().isBadRequest());
        send(post(playersOf(team)), anna, playerJson("Luigi Bianchi", null)).andExpect(status().isBadRequest());
        send(post(playersOf(team)), anna, playerJson("  ", 10)).andExpect(status().isBadRequest());
    }

    @Test
    void allowsTheSameShirtNumberInTwoTeams() throws Exception {
        Session anna = accounts.organizer("anna@example.com");
        long redLions = createTeam(anna, "Red Lions", null);
        long blueWolves = createTeam(anna, "Blue Wolves", null);

        send(post(playersOf(redLions)), anna, playerJson("Marco Rossi", 9)).andExpect(status().isCreated());
        send(post(playersOf(blueWolves)), anna, playerJson("Luigi Bianchi", 9)).andExpect(status().isCreated());
    }

    private String playersOf(long teamId) {
        return "/api/teams/" + teamId + "/players";
    }

    private long createTeam(Session organizer, String name, Long managerId) throws Exception {
        String body = send(post("/api/teams"), organizer, """
                {"name": "%s", "managerId": %s}
                """.formatted(name, managerId))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Number id = JsonPath.read(body, "$.id");
        return id.longValue();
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

    private String playerJson(String fullName, Integer shirtNumber) {
        return """
                {"fullName": "%s", "shirtNumber": %s}
                """.formatted(fullName, shirtNumber);
    }
}
