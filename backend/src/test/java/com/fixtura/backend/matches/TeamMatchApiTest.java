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
class TeamMatchApiTest {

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

    // Red Lions and Blue Wolves play one match. Sara manages Red, Paolo manages Green, who is in no tournament.
    // Marco is the referee of the match.
    private record World(Session anna, Session marco, Session sara, Session paolo, long matchId, long red9) {
    }

    private World world() throws Exception {
        Session anna = accounts.organizer("anna@example.com");
        Session marco = accounts.referee(anna, "marco@example.com");
        Session sara = accounts.teamManager(anna, "sara@example.com");
        Session paolo = accounts.teamManager(anna, "paolo@example.com");
        CurrentUser organizer = new CurrentUser(anna.id(), Role.ORGANIZER);

        Pitch pitch = pitchService.create(anna.id(), "Pitch 1", "Campo Rigamonti");
        Team red = teamService.create(anna.id(), "Red Lions", sara.id());
        Team blue = teamService.create(anna.id(), "Blue Wolves", null);
        teamService.create(anna.id(), "Green Hawks", paolo.id());
        Player red9 = playerService.add(organizer, red.getId(), "Red Nine", 9);

        Tournament tournament = tournamentService.create(anna.id(),
                new TournamentRequest("Winter Cup", "LEAGUE", false, KICKOFF, null, null));
        tournamentService.choosePitch(anna.id(), tournament.getId(), pitch.getId());
        tournamentService.enterTeam(anna.id(), tournament.getId(), red.getId(), null);
        tournamentService.enterTeam(anna.id(), tournament.getId(), blue.getId(), null);
        scheduleService.generate(anna.id(), tournament.getId());
        Match match = matchRepository.findByTournamentIdOrderByStartsAtAscIdAsc(tournament.getId()).get(0);

        send(put("/api/matches/" + match.getId() + "/referee"), anna, "{\"refereeId\": " + marco.id() + "}")
                .andExpect(status().isOk());
        return new World(anna, marco, sara, paolo, match.getId(), red9.getId());
    }

    @Test
    void showsTheManagerTheMatchesOfTheirOwnTeam() throws Exception {
        World w = world();

        send(get("/api/team-manager/matches"), w.sara(), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].match.homeTeam").value("Red Lions"))
                .andExpect(jsonPath("$[0].match.awayTeam").value("Blue Wolves"))
                .andExpect(jsonPath("$[0].match.status").value("SCHEDULED"))
                .andExpect(jsonPath("$[0].homeScore").value(0))
                .andExpect(jsonPath("$[0].awayScore").value(0));
    }

    @Test
    void showsTheScoreOnceTheRefereeHasRecordedAGoal() throws Exception {
        World w = world();
        send(post("/api/matches/" + w.matchId() + "/start"), w.marco(), null).andExpect(status().isOk());
        send(post("/api/matches/" + w.matchId() + "/events"), w.marco(),
                "{\"type\": \"GOAL\", \"playerId\": " + w.red9() + ", \"minute\": 12}")
                .andExpect(status().isCreated());

        send(get("/api/team-manager/matches"), w.sara(), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].match.status").value("FIRST_HALF"))
                .andExpect(jsonPath("$[0].homeScore").value(1))
                .andExpect(jsonPath("$[0].awayScore").value(0));
    }

    @Test
    void showsAManagerWhoseTeamPlaysNowhereAnEmptyList() throws Exception {
        World w = world();

        send(get("/api/team-manager/matches"), w.paolo(), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void doesNotFindAManagerWithoutATeam() throws Exception {
        World w = world();
        Session nobody = accounts.teamManager(w.anna(), "nobody@example.com");

        send(get("/api/team-manager/matches"), nobody, null).andExpect(status().isNotFound());
    }

    @Test
    void refusesEverybodyWhoIsNotATeamManager() throws Exception {
        World w = world();

        send(get("/api/team-manager/matches"), null, null).andExpect(status().isUnauthorized());
        send(get("/api/team-manager/matches"), w.anna(), null).andExpect(status().isForbidden());
        send(get("/api/team-manager/matches"), w.marco(), null).andExpect(status().isForbidden());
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
