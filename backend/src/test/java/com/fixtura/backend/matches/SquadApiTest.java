package com.fixtura.backend.matches;

import com.fixtura.backend.identity.CurrentUser;
import com.fixtura.backend.identity.Role;
import com.fixtura.backend.pitches.Pitch;
import com.fixtura.backend.pitches.PitchService;
import com.fixtura.backend.support.Accounts;
import com.fixtura.backend.support.Accounts.Session;
import com.fixtura.backend.teams.Team;
import com.fixtura.backend.teams.PlayerService;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class SquadApiTest {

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

    // An organizer with a referee, a second referee and a team manager. A league of two teams with one match.
    private record World(Session anna, Session marco, Session luca, Session sara, long matchId, long redTeamId) {
    }

    private World leagueWorld() throws Exception {
        Session anna = accounts.organizer("anna@example.com");
        Session marco = accounts.referee(anna, "marco@example.com");
        Session luca = accounts.referee(anna, "luca@example.com");
        Session sara = accounts.teamManager(anna, "sara@example.com");
        CurrentUser organizer = new CurrentUser(anna.id(), Role.ORGANIZER);

        Pitch pitch = pitchService.create(anna.id(), "Pitch 1", "Campo Rigamonti");
        Team red = teamService.create(anna.id(), "Red Lions", null);
        Team blue = teamService.create(anna.id(), "Blue Wolves", null);
        // Added in the wrong order on purpose: the squad must be listed by shirt number.
        playerService.add(organizer, red.getId(), "Red Ten", 10);
        playerService.add(organizer, red.getId(), "Red Nine", 9);
        playerService.add(organizer, blue.getId(), "Blue Seven", 7);

        Tournament tournament = tournamentService.create(anna.id(),
                new TournamentRequest("Winter Cup", "LEAGUE", false, KICKOFF, null, null));
        tournamentService.choosePitch(anna.id(), tournament.getId(), pitch.getId());
        tournamentService.enterTeam(anna.id(), tournament.getId(), red.getId(), null);
        tournamentService.enterTeam(anna.id(), tournament.getId(), blue.getId(), null);
        scheduleService.generate(anna.id(), tournament.getId());
        Match match = matchRepository.findByTournamentIdOrderByStartsAtAscIdAsc(tournament.getId()).get(0);

        send(put("/api/matches/" + match.getId() + "/referee"), anna, "{\"refereeId\": " + marco.id() + "}")
                .andExpect(status().isOk());
        return new World(anna, marco, luca, sara, match.getId(), red.getId());
    }

    @Test
    void showsTheRefereeThePlayersOfBothTeamsByShirtNumber() throws Exception {
        World w = leagueWorld();

        send(get(url(w)), w.marco(), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.home.teamName").value("Red Lions"))
                .andExpect(jsonPath("$.home.teamId").value(w.redTeamId()))
                .andExpect(jsonPath("$.home.players.length()").value(2))
                .andExpect(jsonPath("$.home.players[0].fullName").value("Red Nine"))
                .andExpect(jsonPath("$.home.players[0].shirtNumber").value(9))
                .andExpect(jsonPath("$.home.players[1].fullName").value("Red Ten"))
                .andExpect(jsonPath("$.away.teamName").value("Blue Wolves"))
                .andExpect(jsonPath("$.away.players.length()").value(1))
                .andExpect(jsonPath("$.away.players[0].fullName").value("Blue Seven"));
    }

    @Test
    void refusesEverybodyExceptTheRefereeOfTheMatch() throws Exception {
        World w = leagueWorld();

        send(get(url(w)), null, null).andExpect(status().isUnauthorized());
        // The organizer does not take part in the match, and a team manager is not a referee.
        send(get(url(w)), w.anna(), null).andExpect(status().isForbidden());
        send(get(url(w)), w.sara(), null).andExpect(status().isForbidden());
        // Another referee does not find the match.
        send(get(url(w)), w.luca(), null).andExpect(status().isNotFound());
    }

    @Test
    void refusesWhenTheTeamsOfAKnockoutMatchAreNotKnownYet() throws Exception {
        Session anna = accounts.organizer("anna@example.com");
        Session marco = accounts.referee(anna, "marco@example.com");
        Pitch pitch = pitchService.create(anna.id(), "Pitch 1", "Campo Rigamonti");
        Tournament cup = tournamentService.create(anna.id(),
                new TournamentRequest("Cup", "KNOCKOUT", false, KICKOFF, null, null));
        tournamentService.choosePitch(anna.id(), cup.getId(), pitch.getId());
        for (String name : new String[]{"Red Lions", "Blue Wolves", "Green Hawks"}) {
            Team team = teamService.create(anna.id(), name, null);
            tournamentService.enterTeam(anna.id(), cup.getId(), team.getId(), null);
        }
        scheduleService.generate(anna.id(), cup.getId());

        // With three teams, the best seed waits in the final for the winner of the first match.
        Match finalMatch = matchRepository.findByTournamentIdOrderByStartsAtAscIdAsc(cup.getId()).stream()
                .filter(match -> match.getRoundNumber() == 2)
                .findFirst().orElseThrow();
        send(put("/api/matches/" + finalMatch.getId() + "/referee"), anna, "{\"refereeId\": " + marco.id() + "}")
                .andExpect(status().isOk());

        send(get("/api/matches/" + finalMatch.getId() + "/squads"), marco, null)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("The teams of this match are not known yet"));
    }

    private String url(World w) {
        return "/api/matches/" + w.matchId() + "/squads";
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
