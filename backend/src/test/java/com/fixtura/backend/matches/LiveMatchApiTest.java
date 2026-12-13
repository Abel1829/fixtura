package com.fixtura.backend.matches;

import com.fixtura.backend.identity.CurrentUser;
import com.fixtura.backend.identity.Role;
import com.fixtura.backend.pitches.Pitch;
import com.fixtura.backend.pitches.PitchService;
import com.fixtura.backend.support.Accounts;
import com.fixtura.backend.support.Accounts.Session;
import com.fixtura.backend.teams.Player;
import com.fixtura.backend.teams.PlayerService;
import com.fixtura.backend.teams.Team;
import com.fixtura.backend.teams.TeamService;
import com.fixtura.backend.tournaments.Tournament;
import com.fixtura.backend.tournaments.TournamentRequest;
import com.fixtura.backend.tournaments.TournamentService;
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

import java.time.OffsetDateTime;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class LiveMatchApiTest {

    private static final OffsetDateTime KICKOFF = OffsetDateTime.parse("2027-01-02T10:00:00+01:00");

    @Autowired
    private MockMvc mvc;

    @Autowired
    private PitchService pitchService;

    @Autowired
    private TeamService teamService;

    @Autowired
    private PlayerService playerService;

    @Autowired
    private TournamentService tournamentService;

    @Autowired
    private ScheduleService scheduleService;

    @Autowired
    private MatchRepository matchRepository;

    private Accounts accounts;

    @BeforeEach
    void createHelper() {
        accounts = new Accounts(mvc);
    }

    // An organizer with a referee, a team manager, and a league of two teams with one match. Red plays at home.
    private record World(Session anna, Session marco, Session sara, long matchId, long red9, long blue9) {
    }

    private World world() throws Exception {
        Session anna = accounts.organizer("anna@example.com");
        Session marco = accounts.referee(anna, "marco@example.com");
        Session sara = accounts.teamManager(anna, "sara@example.com");
        CurrentUser organizer = new CurrentUser(anna.id(), Role.ORGANIZER);

        Pitch pitch = pitchService.create(anna.id(), "Pitch 1", "Campo Rigamonti");
        Team red = teamService.create(anna.id(), "Red Lions", null);
        Team blue = teamService.create(anna.id(), "Blue Wolves", null);
        Player red9 = playerService.add(organizer, red.getId(), "Red Nine", 9);
        Player blue9 = playerService.add(organizer, blue.getId(), "Blue Nine", 9);

        Tournament tournament = tournamentService.create(anna.id(),
                new TournamentRequest("Winter Cup", "LEAGUE", false, KICKOFF, null, null));
        tournamentService.choosePitch(anna.id(), tournament.getId(), pitch.getId());
        tournamentService.enterTeam(anna.id(), tournament.getId(), red.getId(), null);
        tournamentService.enterTeam(anna.id(), tournament.getId(), blue.getId(), null);
        scheduleService.generate(anna.id(), tournament.getId());
        Match match = matchRepository.findByTournamentIdOrderByStartsAtAscIdAsc(tournament.getId()).get(0);

        return new World(anna, marco, sara, match.getId(), red9.getId(), blue9.getId());
    }

    @Test
    void letsTheRefereePlayAMatchFromTheStartToTheEnd() throws Exception {
        World w = world();

        send(put("/api/matches/" + w.matchId() + "/referee"), w.anna(), "{\"refereeId\": " + w.marco().id() + "}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.refereeId").value(w.marco().id()));
        send(get("/api/referee/matches"), w.marco(), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].homeTeam").value("Red Lions"))
                .andExpect(jsonPath("$[0].awayTeam").value("Blue Wolves"));

        send(post(url(w, "start")), w.marco(), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.match.status").value("FIRST_HALF"));
        send(post(url(w, "events")), w.marco(), event("GOAL", w.red9(), 12))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.homeScore").value(1))
                .andExpect(jsonPath("$.awayScore").value(0))
                .andExpect(jsonPath("$.events.length()").value(1))
                .andExpect(jsonPath("$.events[0].playerName").value("Red Nine"));
        send(post(url(w, "half-time")), w.marco(), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.match.status").value("HALF_TIME"));
        send(post(url(w, "second-half")), w.marco(), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.match.status").value("SECOND_HALF"));
        send(post(url(w, "events")), w.marco(), event("GOAL", w.blue9(), 70))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.homeScore").value(1))
                .andExpect(jsonPath("$.awayScore").value(1));
        send(post(url(w, "end")), w.marco(), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.match.status").value("FINISHED"));

        // The organizer can look at the finished match, with its score.
        send(get("/api/matches/" + w.matchId()), w.anna(), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.homeScore").value(1))
                .andExpect(jsonPath("$.awayScore").value(1))
                .andExpect(jsonPath("$.events.length()").value(2));
    }

    @Test
    void letsTheRefereeTakeAwayAnEventAndTheScoreFollows() throws Exception {
        World w = world();
        assign(w);
        send(post(url(w, "start")), w.marco(), null).andExpect(status().isOk());
        String body = send(post(url(w, "events")), w.marco(), event("GOAL", w.red9(), 12))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Number eventId = JsonPath.read(body, "$.events[0].id");

        send(delete(url(w, "events/" + eventId)), w.marco(), null).andExpect(status().isNoContent());

        send(get("/api/matches/" + w.matchId()), w.marco(), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.homeScore").value(0))
                .andExpect(jsonPath("$.events.length()").value(0));
    }

    @Test
    void answersWithTheRightStatusForWrongRequests() throws Exception {
        World w = world();
        assign(w);

        send(post(url(w, "events")), w.marco(), event("GOAL", w.red9(), 12)).andExpect(status().isConflict());
        send(post(url(w, "end")), w.marco(), null).andExpect(status().isConflict());

        send(post(url(w, "start")), w.marco(), null).andExpect(status().isOk());
        send(post(url(w, "events")), w.marco(), event("PENALTY", w.red9(), 12))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("The type of the event is not valid"));
        send(post(url(w, "events")), w.marco(), event("GOAL", w.red9(), 200)).andExpect(status().isBadRequest());
        send(put("/api/matches/" + w.matchId() + "/referee"), w.anna(), "{\"refereeId\": " + w.marco().id() + "}")
                .andExpect(status().isConflict());
    }

    @Test
    void refusesARefereeWhoDoesNotBelongToTheOrganizer() throws Exception {
        World w = world();
        Session luca = accounts.organizer("luca@example.com");
        Session giulia = accounts.referee(luca, "giulia@example.com");

        send(put("/api/matches/" + w.matchId() + "/referee"), w.anna(), "{\"refereeId\": " + giulia.id() + "}")
                .andExpect(status().isBadRequest());
    }

    @Test
    void refusesRequestsWithoutAToken() throws Exception {
        World w = world();

        send(put("/api/matches/" + w.matchId() + "/referee"), null, "{\"refereeId\": 1}").andExpect(status().isUnauthorized());
        send(get("/api/referee/matches"), null, null).andExpect(status().isUnauthorized());
        send(get("/api/matches/" + w.matchId()), null, null).andExpect(status().isUnauthorized());
        send(post(url(w, "start")), null, null).andExpect(status().isUnauthorized());
        send(post(url(w, "events")), null, event("GOAL", w.red9(), 1)).andExpect(status().isUnauthorized());
    }

    @Test
    void forbidsTheOrganizerOnEveryActionOfTheReferee() throws Exception {
        World w = world();
        assign(w);

        send(get("/api/referee/matches"), w.anna(), null).andExpect(status().isForbidden());
        send(post(url(w, "start")), w.anna(), null).andExpect(status().isForbidden());
        send(post(url(w, "half-time")), w.anna(), null).andExpect(status().isForbidden());
        send(post(url(w, "second-half")), w.anna(), null).andExpect(status().isForbidden());
        send(post(url(w, "end")), w.anna(), null).andExpect(status().isForbidden());
        send(post(url(w, "events")), w.anna(), event("GOAL", w.red9(), 1)).andExpect(status().isForbidden());
        send(delete(url(w, "events/1")), w.anna(), null).andExpect(status().isForbidden());
    }

    @Test
    void forbidsTheRefereeToAssignAReferee() throws Exception {
        World w = world();

        send(put("/api/matches/" + w.matchId() + "/referee"), w.marco(), "{\"refereeId\": " + w.marco().id() + "}")
                .andExpect(status().isForbidden());
    }

    @Test
    void forbidsTheTeamManagerOnEveryMatchAddress() throws Exception {
        World w = world();
        assign(w);

        send(put("/api/matches/" + w.matchId() + "/referee"), w.sara(), "{\"refereeId\": " + w.marco().id() + "}")
                .andExpect(status().isForbidden());
        send(get("/api/matches/" + w.matchId()), w.sara(), null).andExpect(status().isForbidden());
        send(get("/api/referee/matches"), w.sara(), null).andExpect(status().isForbidden());
        send(post(url(w, "start")), w.sara(), null).andExpect(status().isForbidden());
        send(post(url(w, "events")), w.sara(), event("GOAL", w.red9(), 1)).andExpect(status().isForbidden());
    }

    @Test
    void showsAnotherRefereeAndAnotherOrganizerNothingAboutTheMatch() throws Exception {
        World w = world();
        assign(w);
        Session paolo = accounts.referee(w.anna(), "paolo@example.com");
        Session luca = accounts.organizer("luca@example.com");

        send(get("/api/matches/" + w.matchId()), paolo, null).andExpect(status().isNotFound());
        send(post(url(w, "start")), paolo, null).andExpect(status().isNotFound());
        send(post(url(w, "events")), paolo, event("GOAL", w.red9(), 1)).andExpect(status().isNotFound());
        send(get("/api/referee/matches"), paolo, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        send(get("/api/matches/" + w.matchId()), luca, null).andExpect(status().isNotFound());
        send(put("/api/matches/" + w.matchId() + "/referee"), luca, "{\"refereeId\": " + paolo.id() + "}")
                .andExpect(status().isNotFound());
    }

    private void assign(World w) throws Exception {
        send(put("/api/matches/" + w.matchId() + "/referee"), w.anna(), "{\"refereeId\": " + w.marco().id() + "}")
                .andExpect(status().isOk());
    }

    private String url(World w, String path) {
        return "/api/matches/" + w.matchId() + "/" + path;
    }

    private String event(String type, long playerId, int minute) {
        return """
                {"type": "%s", "playerId": %s, "minute": %s}
                """.formatted(type, playerId, minute);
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
