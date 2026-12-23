package com.fixtura.backend.publicapi;

import com.fixtura.backend.identity.CurrentUser;
import com.fixtura.backend.identity.Role;
import com.fixtura.backend.identity.UserService;
import com.fixtura.backend.matches.EventRequest;
import com.fixtura.backend.matches.MatchEventService;
import com.fixtura.backend.matches.MatchService;
import com.fixtura.backend.matches.MatchStatus;
import com.fixtura.backend.matches.MatchView;
import com.fixtura.backend.matches.ScheduleService;
import com.fixtura.backend.pitches.Pitch;
import com.fixtura.backend.pitches.PitchService;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Every request in this class is sent without a token, like a spectator does.
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class PublicApiTest {

    private static final OffsetDateTime KICKOFF = OffsetDateTime.parse("2027-01-02T10:00:00+01:00");

    @Autowired
    private MockMvc mvc;

    @Autowired
    private UserService userService;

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
    private MatchService matchService;

    @Autowired
    private MatchEventService eventService;

    private CurrentUser anna;
    private CurrentUser marco;
    private Pitch pitch;
    private final Map<String, Player> playerOfTeam = new HashMap<>();
    private int tournamentCounter;

    @BeforeEach
    void createAnOrganizerAReferee() {
        Long annaId = userService.registerOrganizer("anna@example.com", "secret-password", "Anna").getId();
        Long marcoId = userService.createUserForOrganizer(annaId, "marco@example.com", "secret-password", "Marco", Role.REFEREE).getId();
        anna = new CurrentUser(annaId, Role.ORGANIZER);
        marco = new CurrentUser(marcoId, Role.REFEREE);
        pitch = pitchService.create(annaId, "Pitch 1", "Campo Rigamonti");
    }

    @Test
    void doesNotShowADraftOnAnyPublicAddress() throws Exception {
        Tournament draft = tournamentService.create(anna.id(),
                new TournamentRequest("Winter Cup", "LEAGUE", false, KICKOFF, null, null));

        mvc.perform(get("/api/public/tournaments"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
        mvc.perform(get("/api/public/tournaments/" + draft.getId())).andExpect(status().isNotFound());
        mvc.perform(get("/api/public/tournaments/" + draft.getId() + "/matches")).andExpect(status().isNotFound());
        mvc.perform(get("/api/public/tournaments/" + draft.getId() + "/standings")).andExpect(status().isNotFound());
        mvc.perform(get("/api/public/tournaments/" + draft.getId() + "/bracket")).andExpect(status().isNotFound());
    }

    @Test
    void showsAScheduledTournamentWithItsTeamsAndPitchesAndNothingAboutTheOrganizer() throws Exception {
        Tournament league = scheduledTournament("Winter Cup", "LEAGUE", 2);

        mvc.perform(get("/api/public/tournaments"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].name").value("Winter Cup"))
                .andExpect(jsonPath("$[0].status").value("RUNNING"))
                .andExpect(jsonPath("$[0].organizerId").doesNotExist());

        mvc.perform(get("/api/public/tournaments/" + league.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tournament.format").value("LEAGUE"))
                .andExpect(jsonPath("$.teams.length()").value(2))
                .andExpect(jsonPath("$.teams[0].name").value("Team 1"))
                .andExpect(jsonPath("$.pitches[0].name").value("Pitch 1"))
                .andExpect(jsonPath("$.pitches[0].locationName").value("Campo Rigamonti"));
    }

    @Test
    void showsTheMatchesWithTheirScoreAndNothingPrivate() throws Exception {
        Tournament league = scheduledTournament("Winter Cup", "LEAGUE", 2);
        MatchView match = scheduleService.list(anna.id(), league.getId()).get(0);
        play(match, 2, 1);

        mvc.perform(get("/api/public/tournaments/" + league.getId() + "/matches"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].homeTeam").value("Team 1"))
                .andExpect(jsonPath("$[0].awayTeam").value("Team 2"))
                .andExpect(jsonPath("$[0].homeScore").value(2))
                .andExpect(jsonPath("$[0].awayScore").value(1))
                .andExpect(jsonPath("$[0].status").value("FINISHED"))
                .andExpect(jsonPath("$[0].pitchName").value("Pitch 1"))
                .andExpect(jsonPath("$[0].tournamentName").value("Winter Cup"))
                .andExpect(jsonPath("$[0].refereeId").doesNotExist());
    }

    @Test
    void showsTheLeagueTable() throws Exception {
        Tournament league = scheduledTournament("Winter Cup", "LEAGUE", 2);
        play(scheduleService.list(anna.id(), league.getId()).get(0), 2, 1);

        mvc.perform(get("/api/public/tournaments/" + league.getId() + "/standings"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].position").value(1))
                .andExpect(jsonPath("$[0].teamName").value("Team 1"))
                .andExpect(jsonPath("$[0].points").value(3))
                .andExpect(jsonPath("$[0].goalDifference").value(1))
                .andExpect(jsonPath("$[1].teamName").value("Team 2"))
                .andExpect(jsonPath("$[1].points").value(0));
    }

    @Test
    void showsTheBracketOfAKnockoutByRoundWithTheirNames() throws Exception {
        Tournament cup = scheduledTournament("Cup", "KNOCKOUT", 4);

        mvc.perform(get("/api/public/tournaments/" + cup.getId() + "/bracket"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rounds.length()").value(2))
                .andExpect(jsonPath("$.rounds[0].name").value("Semi-finals"))
                .andExpect(jsonPath("$.rounds[0].matches.length()").value(2))
                .andExpect(jsonPath("$.rounds[0].matches[0].homeTeam").value("Team 1"))
                .andExpect(jsonPath("$.rounds[0].matches[0].awayTeam").value("Team 4"))
                .andExpect(jsonPath("$.rounds[1].name").value("Final"))
                .andExpect(jsonPath("$.rounds[1].matches.length()").value(1))
                .andExpect(jsonPath("$.rounds[1].matches[0].homeTeam").isEmpty());
    }

    @Test
    void answersWith400ForABracketOfALeagueAndATableOfAKnockout() throws Exception {
        Tournament league = scheduledTournament("Winter Cup", "LEAGUE", 2);
        Tournament cup = scheduledTournament("Cup", "KNOCKOUT", 2);

        mvc.perform(get("/api/public/tournaments/" + league.getId() + "/bracket"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Only a knockout has a bracket"));
        mvc.perform(get("/api/public/tournaments/" + cup.getId() + "/standings"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Only a league has a table"));
    }

    @Test
    void showsALiveMatchWithItsEventsAndRemovesItFromTheLiveListWhenItEnds() throws Exception {
        Tournament league = scheduledTournament("Winter Cup", "LEAGUE", 2);
        MatchView match = scheduleService.list(anna.id(), league.getId()).get(0);
        matchService.assignReferee(anna.id(), match.id(), marco.id());
        matchService.advance(marco, match.id(), MatchStatus.FIRST_HALF);
        eventService.record(marco, match.id(), new EventRequest("GOAL", playerOfTeam.get("Team 1").getId(), null, 12, null));

        mvc.perform(get("/api/public/matches/" + match.id()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.match.status").value("FIRST_HALF"))
                .andExpect(jsonPath("$.match.homeScore").value(1))
                .andExpect(jsonPath("$.match.awayScore").value(0))
                .andExpect(jsonPath("$.events.length()").value(1))
                .andExpect(jsonPath("$.events[0].type").value("GOAL"))
                .andExpect(jsonPath("$.events[0].minute").value(12))
                .andExpect(jsonPath("$.events[0].playerName").value("Team 1 Nine"));

        mvc.perform(get("/api/public/live"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(match.id()))
                .andExpect(jsonPath("$[0].homeScore").value(1));

        matchService.advance(marco, match.id(), MatchStatus.HALF_TIME);
        matchService.advance(marco, match.id(), MatchStatus.SECOND_HALF);
        matchService.advance(marco, match.id(), MatchStatus.FINISHED);

        mvc.perform(get("/api/public/live"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void answersWith404ForAMatchOrATournamentThatDoesNotExist() throws Exception {
        mvc.perform(get("/api/public/matches/999999")).andExpect(status().isNotFound());
        mvc.perform(get("/api/public/tournaments/999999")).andExpect(status().isNotFound());
    }

    @Test
    void letsTheAnswerBeKeptForAFewSeconds() throws Exception {
        mvc.perform(get("/api/public/tournaments"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", containsString("max-age=3")))
                .andExpect(header().string("Cache-Control", containsString("public")));
    }

    @Test
    void opensOnlyTheReadingAddressesOfTheSpectators() throws Exception {
        mvc.perform(post("/api/public/tournaments")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/tournaments")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/users")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/teams")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/me")).andExpect(status().isUnauthorized());
    }

    // ---------- helpers ----------

    // A tournament with the given number of teams, scheduled on one pitch, so it is running.
    // The teams of the first tournament are "Team 1", "Team 2" and so on. Later tournaments get their own names
    // ("T2 Team 1"), and start on another day, so that the pitch is free.
    private Tournament scheduledTournament(String name, String format, int teamCount) {
        tournamentCounter++;
        String prefix = tournamentCounter == 1 ? "" : "T" + tournamentCounter + " ";
        OffsetDateTime kickoff = KICKOFF.plusDays((tournamentCounter - 1) * 3L);

        Tournament tournament = tournamentService.create(anna.id(),
                new TournamentRequest(name, format, false, kickoff, null, null));
        tournamentService.choosePitch(anna.id(), tournament.getId(), pitch.getId());
        for (int i = 1; i <= teamCount; i++) {
            String teamName = prefix + "Team " + i;
            Team team = teamService.create(anna.id(), teamName, null);
            playerOfTeam.put(teamName, playerService.add(anna, team.getId(), teamName + " Nine", 9));
            tournamentService.enterTeam(anna.id(), tournament.getId(), team.getId(), null);
        }
        scheduleService.generate(anna.id(), tournament.getId());
        return tournament;
    }

    private void play(MatchView match, int homeGoals, int awayGoals) {
        matchService.assignReferee(anna.id(), match.id(), marco.id());
        matchService.advance(marco, match.id(), MatchStatus.FIRST_HALF);
        goals(match.id(), match.homeTeam(), homeGoals);
        goals(match.id(), match.awayTeam(), awayGoals);
        matchService.advance(marco, match.id(), MatchStatus.HALF_TIME);
        matchService.advance(marco, match.id(), MatchStatus.SECOND_HALF);
        matchService.advance(marco, match.id(), MatchStatus.FINISHED);
    }

    private void goals(Long matchId, String team, int count) {
        for (int i = 0; i < count; i++) {
            eventService.record(marco, matchId,
                    new EventRequest("GOAL", playerOfTeam.get(team).getId(), null, 10 + i, null));
        }
    }
}
