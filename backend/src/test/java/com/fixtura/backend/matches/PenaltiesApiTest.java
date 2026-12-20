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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class PenaltiesApiTest {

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

    private Accounts accounts;

    @BeforeEach
    void createHelper() {
        accounts = new Accounts(mvc);
    }

    // A knockout of two teams, which is only the final. Red plays at home.
    private record World(Session anna, Session marco, Session sara, long tournamentId, long matchId,
                         long redPlayer, long bluePlayer) {
    }

    private World world() throws Exception {
        Session anna = accounts.organizer("anna@example.com");
        Session marco = accounts.referee(anna, "marco@example.com");
        Session sara = accounts.teamManager(anna, "sara@example.com");
        CurrentUser organizer = new CurrentUser(anna.id(), Role.ORGANIZER);

        Pitch pitch = pitchService.create(anna.id(), "Pitch 1", "Campo Rigamonti");
        Team red = teamService.create(anna.id(), "Red Lions", null);
        Team blue = teamService.create(anna.id(), "Blue Wolves", null);
        Player redPlayer = playerService.add(organizer, red.getId(), "Red Nine", 9);
        Player bluePlayer = playerService.add(organizer, blue.getId(), "Blue Nine", 9);

        Tournament cup = tournamentService.create(anna.id(),
                new TournamentRequest("Cup", "KNOCKOUT", false, KICKOFF, null, null));
        tournamentService.choosePitch(anna.id(), cup.getId(), pitch.getId());
        tournamentService.enterTeam(anna.id(), cup.getId(), red.getId(), null);
        tournamentService.enterTeam(anna.id(), cup.getId(), blue.getId(), null);
        MatchView match = scheduleService.generate(anna.id(), cup.getId()).get(0);

        send(put("/api/matches/" + match.id() + "/referee"), anna, "{\"refereeId\": " + marco.id() + "}")
                .andExpect(status().isOk());
        return new World(anna, marco, sara, cup.getId(), match.id(), redPlayer.getId(), bluePlayer.getId());
    }

    // The match is in the second half, and it is level at 1 to 1.
    private void playUntilLevelInTheSecondHalf(World w) throws Exception {
        send(post(url(w, "start")), w.marco(), null).andExpect(status().isOk());
        send(post(url(w, "events")), w.marco(), goal(w.redPlayer(), 10)).andExpect(status().isCreated());
        send(post(url(w, "events")), w.marco(), goal(w.bluePlayer(), 20)).andExpect(status().isCreated());
        send(post(url(w, "half-time")), w.marco(), null).andExpect(status().isOk());
        send(post(url(w, "second-half")), w.marco(), null).andExpect(status().isOk());
    }

    @Test
    void decidesALevelMatchWithAPenaltyShootOutAndFinishesTheTournament() throws Exception {
        World w = world();
        playUntilLevelInTheSecondHalf(w);

        send(post(url(w, "end")), w.marco(), null).andExpect(status().isConflict());

        send(put(url(w, "penalties")), w.marco(), "{\"homePenalties\": 5, \"awayPenalties\": 4}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.match.homePenalties").value(5))
                .andExpect(jsonPath("$.match.awayPenalties").value(4))
                .andExpect(jsonPath("$.homeScore").value(1))
                .andExpect(jsonPath("$.awayScore").value(1));

        send(post(url(w, "end")), w.marco(), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.match.status").value("FINISHED"));

        send(get("/api/tournaments/" + w.tournamentId()), w.anna(), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("FINISHED"));
    }

    @Test
    void answersWith400ForPenaltiesWithoutAWinner() throws Exception {
        World w = world();
        playUntilLevelInTheSecondHalf(w);

        send(put(url(w, "penalties")), w.marco(), "{\"homePenalties\": 4, \"awayPenalties\": 4}")
                .andExpect(status().isBadRequest());
        send(put(url(w, "penalties")), w.marco(), "{\"homePenalties\": 4}")
                .andExpect(status().isBadRequest());
    }

    @Test
    void answersWith409WhenThePenaltiesAreNotNeeded() throws Exception {
        World w = world();
        send(post(url(w, "start")), w.marco(), null).andExpect(status().isOk());
        send(post(url(w, "events")), w.marco(), goal(w.redPlayer(), 10)).andExpect(status().isCreated());
        send(post(url(w, "half-time")), w.marco(), null).andExpect(status().isOk());
        send(post(url(w, "second-half")), w.marco(), null).andExpect(status().isOk());

        send(put(url(w, "penalties")), w.marco(), "{\"homePenalties\": 5, \"awayPenalties\": 4}")
                .andExpect(status().isConflict());
    }

    @Test
    void refusesARequestWithoutATokenAndForbidsOrganizerAndTeamManager() throws Exception {
        World w = world();
        String body = "{\"homePenalties\": 5, \"awayPenalties\": 4}";

        send(put(url(w, "penalties")), null, body).andExpect(status().isUnauthorized());
        send(put(url(w, "penalties")), w.anna(), body).andExpect(status().isForbidden());
        send(put(url(w, "penalties")), w.sara(), body).andExpect(status().isForbidden());
    }

    @Test
    void showsAnotherRefereeNothingAboutTheMatch() throws Exception {
        World w = world();
        Session paolo = accounts.referee(w.anna(), "paolo@example.com");

        send(put(url(w, "penalties")), paolo, "{\"homePenalties\": 5, \"awayPenalties\": 4}")
                .andExpect(status().isNotFound());
    }

    private String url(World w, String path) {
        return "/api/matches/" + w.matchId() + "/" + path;
    }

    private String goal(long playerId, int minute) {
        return """
                {"type": "GOAL", "playerId": %s, "minute": %s}
                """.formatted(playerId, minute);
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
