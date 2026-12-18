package com.fixtura.backend.matches;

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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ScheduleApiTest {

    @Autowired
    private MockMvc mvc;

    private Accounts accounts;

    @BeforeEach
    void createHelper() {
        accounts = new Accounts(mvc);
    }

    @Test
    void makesTheScheduleAndShowsTheMatches() throws Exception {
        Session anna = accounts.organizer("anna@example.com");
        long tournament = readyTournament(anna, "LEAGUE", 4, 2);

        send(post("/api/tournaments/" + tournament + "/schedule"), anna, null)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.length()").value(6))
                .andExpect(jsonPath("$[0].round").value(1))
                .andExpect(jsonPath("$[0].status").value("SCHEDULED"))
                .andExpect(jsonPath("$[0].homeTeam").isNotEmpty())
                .andExpect(jsonPath("$[0].awayTeam").isNotEmpty())
                .andExpect(jsonPath("$[0].pitchName").isNotEmpty());

        send(get("/api/tournaments/" + tournament + "/matches"), anna, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(6));
        send(get("/api/tournaments/" + tournament), anna, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RUNNING"));
    }

    @Test
    void makesTheScheduleOnlyOnceAndLocksTheSetup() throws Exception {
        Session anna = accounts.organizer("anna@example.com");
        long tournament = readyTournament(anna, "LEAGUE", 4, 1);
        long extraTeam = createTeam(anna, "Late Team");
        send(post("/api/tournaments/" + tournament + "/schedule"), anna, null).andExpect(status().isCreated());

        send(post("/api/tournaments/" + tournament + "/schedule"), anna, null).andExpect(status().isConflict());
        send(post("/api/tournaments/" + tournament + "/entries"), anna, "{\"teamId\": " + extraTeam + "}")
                .andExpect(status().isConflict());
    }

    @Test
    void answersWith400ForTooFewTeamsAndNoPitch() throws Exception {
        Session anna = accounts.organizer("anna@example.com");

        long oneTeam = readyTournament(anna, "LEAGUE", 1, 1);
        send(post("/api/tournaments/" + oneTeam + "/schedule"), anna, null)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("A league needs at least 2 teams"));

        long noPitch = readyTournament(anna, "LEAGUE", 4, 0);
        send(post("/api/tournaments/" + noPitch + "/schedule"), anna, null)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Choose at least one pitch for the tournament"));

        long oneTeamKnockout = readyTournament(anna, "KNOCKOUT", 1, 1);
        send(post("/api/tournaments/" + oneTeamKnockout + "/schedule"), anna, null)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("A knockout needs at least 2 teams"));
    }

    @Test
    void makesTheBracketOfAKnockout() throws Exception {
        Session anna = accounts.organizer("anna@example.com");
        long knockout = readyTournament(anna, "KNOCKOUT", 4, 2);

        send(post("/api/tournaments/" + knockout + "/schedule"), anna, null)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].round").value(1))
                .andExpect(jsonPath("$[0].nextMatchSlot").value("HOME"))
                .andExpect(jsonPath("$[1].nextMatchSlot").value("AWAY"))
                .andExpect(jsonPath("$[2].round").value(2))
                .andExpect(jsonPath("$[2].homeTeam").isEmpty())
                .andExpect(jsonPath("$[2].nextMatchId").isEmpty());
    }

    @Test
    void refusesARequestWithoutAToken() throws Exception {
        send(post("/api/tournaments/1/schedule"), null, null).andExpect(status().isUnauthorized());
        send(get("/api/tournaments/1/matches"), null, null).andExpect(status().isUnauthorized());
    }

    @Test
    void forbidsARefereeAndATeamManager() throws Exception {
        Session anna = accounts.organizer("anna@example.com");
        Session marco = accounts.referee(anna, "marco@example.com");
        Session sara = accounts.teamManager(anna, "sara@example.com");

        for (Session user : new Session[] {marco, sara}) {
            send(post("/api/tournaments/1/schedule"), user, null).andExpect(status().isForbidden());
            send(get("/api/tournaments/1/matches"), user, null).andExpect(status().isForbidden());
        }
    }

    @Test
    void showsAnotherOrganizerNothingAboutTheTournamentOfAnna() throws Exception {
        Session anna = accounts.organizer("anna@example.com");
        Session luca = accounts.organizer("luca@example.com");
        long tournament = readyTournament(anna, "LEAGUE", 4, 1);

        send(post("/api/tournaments/" + tournament + "/schedule"), luca, null).andExpect(status().isNotFound());
        send(get("/api/tournaments/" + tournament + "/matches"), luca, null).andExpect(status().isNotFound());
    }

    // A tournament in the draft state with the given number of teams and pitches.
    private long readyTournament(Session organizer, String format, int teamCount, int pitchCount) throws Exception {
        long tournament = idOf(send(post("/api/tournaments"), organizer, """
                {"name": "Cup %s", "format": "%s", "firstKickoff": "2027-01-02T10:00:00+01:00"}
                """.formatted(System.nanoTime(), format))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString());
        for (int i = 0; i < pitchCount; i++) {
            long pitch = idOf(send(post("/api/pitches"), organizer, """
                    {"name": "Pitch %s", "locationName": "Campo Rigamonti"}
                    """.formatted(System.nanoTime()))
                    .andExpect(status().isCreated())
                    .andReturn().getResponse().getContentAsString());
            send(post("/api/tournaments/" + tournament + "/pitches"), organizer, "{\"pitchId\": " + pitch + "}")
                    .andExpect(status().isCreated());
        }
        for (int i = 0; i < teamCount; i++) {
            long team = createTeam(organizer, "Team " + System.nanoTime());
            send(post("/api/tournaments/" + tournament + "/entries"), organizer, "{\"teamId\": " + team + "}")
                    .andExpect(status().isCreated());
        }
        return tournament;
    }

    private long createTeam(Session organizer, String name) throws Exception {
        return idOf(send(post("/api/teams"), organizer, """
                {"name": "%s", "managerId": null}
                """.formatted(name))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString());
    }

    private long idOf(String body) {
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
}
