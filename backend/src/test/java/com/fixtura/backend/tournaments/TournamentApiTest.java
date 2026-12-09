package com.fixtura.backend.tournaments;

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
class TournamentApiTest {

    @Autowired
    private MockMvc mvc;

    private Accounts accounts;

    @BeforeEach
    void createHelper() {
        accounts = new Accounts(mvc);
    }

    @Test
    void letsAnOrganizerCreateReadChangeAndDeleteATournament() throws Exception {
        Session anna = accounts.organizer("anna@example.com");

        long id = createTournament(anna, "Winter Cup", "LEAGUE");

        send(get("/api/tournaments/" + id), anna, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Winter Cup"))
                .andExpect(jsonPath("$.format").value("LEAGUE"))
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.matchMinutes").value(90))
                .andExpect(jsonPath("$.breakMinutes").value(15));
        send(put("/api/tournaments/" + id), anna, tournamentJson("Spring Cup", "KNOCKOUT", false))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Spring Cup"))
                .andExpect(jsonPath("$.format").value("KNOCKOUT"));
        send(get("/api/tournaments"), anna, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
        send(delete("/api/tournaments/" + id), anna, null).andExpect(status().isNoContent());
        send(get("/api/tournaments/" + id), anna, null).andExpect(status().isNotFound());
    }

    @Test
    void answersWith400ForABadFormatOrADoubleRoundKnockoutAnd409ForADuplicate() throws Exception {
        Session anna = accounts.organizer("anna@example.com");

        send(post("/api/tournaments"), anna, tournamentJson("Cup", "GROUPS", false))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("The format is not valid. Use LEAGUE or KNOCKOUT"));
        send(post("/api/tournaments"), anna, tournamentJson("Cup", "KNOCKOUT", true))
                .andExpect(status().isBadRequest());
        send(post("/api/tournaments"), anna, """
                {"name": "Cup", "format": "LEAGUE"}
                """).andExpect(status().isBadRequest());

        send(post("/api/tournaments"), anna, tournamentJson("Cup", "LEAGUE", false)).andExpect(status().isCreated());
        send(post("/api/tournaments"), anna, tournamentJson("cup", "LEAGUE", false)).andExpect(status().isConflict());
    }

    @Test
    void choosesPitchesAndRemovesThem() throws Exception {
        Session anna = accounts.organizer("anna@example.com");
        long tournament = createTournament(anna, "Winter Cup", "LEAGUE");
        long pitch = createPitch(anna, "Pitch 1", "Campo Rigamonti");

        send(post("/api/tournaments/" + tournament + "/pitches"), anna, "{\"pitchId\": " + pitch + "}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].name").value("Pitch 1"))
                .andExpect(jsonPath("$[0].locationName").value("Campo Rigamonti"));
        send(post("/api/tournaments/" + tournament + "/pitches"), anna, "{\"pitchId\": " + pitch + "}")
                .andExpect(status().isConflict());

        send(delete("/api/tournaments/" + tournament + "/pitches/" + pitch), anna, null)
                .andExpect(status().isNoContent());
        send(get("/api/tournaments/" + tournament + "/pitches"), anna, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void entersTeamsAndRemovesThem() throws Exception {
        Session anna = accounts.organizer("anna@example.com");
        long tournament = createTournament(anna, "Winter Cup", "KNOCKOUT");
        long red = createTeam(anna, "Red Lions");
        long blue = createTeam(anna, "Blue Wolves");

        send(post("/api/tournaments/" + tournament + "/entries"), anna, "{\"teamId\": " + red + "}")
                .andExpect(status().isCreated());
        String entered = send(post("/api/tournaments/" + tournament + "/entries"), anna,
                "{\"teamId\": " + blue + ", \"seed\": 4}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].teamName").value("Red Lions"))
                .andExpect(jsonPath("$[0].seed").value(1))
                .andExpect(jsonPath("$[1].teamName").value("Blue Wolves"))
                .andExpect(jsonPath("$[1].seed").value(4))
                .andReturn().getResponse().getContentAsString();
        Number entryId = JsonPath.read(entered, "$[0].entryId");

        send(post("/api/tournaments/" + tournament + "/entries"), anna, "{\"teamId\": " + red + "}")
                .andExpect(status().isConflict());

        send(delete("/api/tournaments/" + tournament + "/entries/" + entryId), anna, null)
                .andExpect(status().isNoContent());
        send(get("/api/tournaments/" + tournament + "/entries"), anna, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void doesNotAcceptThePitchOrTheTeamOfAnotherOrganizer() throws Exception {
        Session anna = accounts.organizer("anna@example.com");
        Session luca = accounts.organizer("luca@example.com");
        long tournament = createTournament(anna, "Winter Cup", "LEAGUE");
        long lucaPitch = createPitch(luca, "Pitch 1", "Campo Nord");
        long lucaTeam = createTeam(luca, "Yellow Bees");

        send(post("/api/tournaments/" + tournament + "/pitches"), anna, "{\"pitchId\": " + lucaPitch + "}")
                .andExpect(status().isNotFound());
        send(post("/api/tournaments/" + tournament + "/entries"), anna, "{\"teamId\": " + lucaTeam + "}")
                .andExpect(status().isNotFound());
    }

    // Each of the next two tests has one refused delete. After a refusal by the database, the transaction
    // of the test cannot be used any more, so two refusals in one test would hide the second one.
    @Test
    void explainsWhyAPitchOfATournamentCannotBeDeleted() throws Exception {
        Session anna = accounts.organizer("anna@example.com");
        long tournament = createTournament(anna, "Winter Cup", "LEAGUE");
        long pitch = createPitch(anna, "Pitch 1", "Campo Rigamonti");
        send(post("/api/tournaments/" + tournament + "/pitches"), anna, "{\"pitchId\": " + pitch + "}")
                .andExpect(status().isCreated());

        send(delete("/api/pitches/" + pitch), anna, null)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("The pitch is chosen for a tournament, so it cannot be deleted"));
    }

    @Test
    void explainsWhyATeamInATournamentCannotBeDeleted() throws Exception {
        Session anna = accounts.organizer("anna@example.com");
        long tournament = createTournament(anna, "Winter Cup", "LEAGUE");
        long team = createTeam(anna, "Red Lions");
        send(post("/api/tournaments/" + tournament + "/entries"), anna, "{\"teamId\": " + team + "}")
                .andExpect(status().isCreated());

        send(delete("/api/teams/" + team), anna, null)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("The team takes part in a tournament, so it cannot be deleted"));
    }

    @Test
    void refusesARequestWithoutAToken() throws Exception {
        send(get("/api/tournaments"), null, null).andExpect(status().isUnauthorized());
    }

    @Test
    void forbidsARefereeAndATeamManager() throws Exception {
        Session anna = accounts.organizer("anna@example.com");
        Session marco = accounts.referee(anna, "marco@example.com");
        Session sara = accounts.teamManager(anna, "sara@example.com");

        for (Session user : new Session[] {marco, sara}) {
            send(get("/api/tournaments"), user, null).andExpect(status().isForbidden());
            send(post("/api/tournaments"), user, tournamentJson("Cup", "LEAGUE", false))
                    .andExpect(status().isForbidden());
            send(get("/api/tournaments/1/entries"), user, null).andExpect(status().isForbidden());
            send(delete("/api/tournaments/1"), user, null).andExpect(status().isForbidden());
        }
    }

    @Test
    void showsAnotherOrganizerNothingAboutTheTournamentsOfAnna() throws Exception {
        Session anna = accounts.organizer("anna@example.com");
        Session luca = accounts.organizer("luca@example.com");
        long tournament = createTournament(anna, "Winter Cup", "LEAGUE");

        send(get("/api/tournaments/" + tournament), luca, null).andExpect(status().isNotFound());
        send(put("/api/tournaments/" + tournament), luca, tournamentJson("Stolen", "LEAGUE", false))
                .andExpect(status().isNotFound());
        send(delete("/api/tournaments/" + tournament), luca, null).andExpect(status().isNotFound());
        send(get("/api/tournaments/" + tournament + "/pitches"), luca, null).andExpect(status().isNotFound());
        send(get("/api/tournaments/" + tournament + "/entries"), luca, null).andExpect(status().isNotFound());
        send(get("/api/tournaments"), luca, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    private long createTournament(Session organizer, String name, String format) throws Exception {
        return idOf(send(post("/api/tournaments"), organizer, tournamentJson(name, format, false))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString());
    }

    private long createPitch(Session organizer, String name, String location) throws Exception {
        return idOf(send(post("/api/pitches"), organizer, """
                {"name": "%s", "locationName": "%s"}
                """.formatted(name, location))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString());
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

    private String tournamentJson(String name, String format, boolean doubleRound) {
        return """
                {"name": "%s", "format": "%s", "doubleRound": %s, "firstKickoff": "2027-01-02T10:00:00+01:00"}
                """.formatted(name, format, doubleRound);
    }
}
