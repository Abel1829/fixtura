package com.fixtura.backend.matches;

import com.fixtura.backend.identity.CurrentUser;
import com.fixtura.backend.identity.Role;
import com.fixtura.backend.identity.UserService;
import com.fixtura.backend.pitches.Pitch;
import com.fixtura.backend.pitches.PitchService;
import com.fixtura.backend.teams.Player;
import com.fixtura.backend.teams.PlayerService;
import com.fixtura.backend.teams.Team;
import com.fixtura.backend.teams.TeamService;
import com.fixtura.backend.tournaments.InvalidTournamentException;
import com.fixtura.backend.tournaments.Tournament;
import com.fixtura.backend.tournaments.TournamentNotFoundException;
import com.fixtura.backend.tournaments.TournamentRequest;
import com.fixtura.backend.tournaments.TournamentService;
import com.fixtura.backend.matches.StandingsCalculator.StandingRow;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class StandingsServiceTest {

    private static final OffsetDateTime KICKOFF = OffsetDateTime.parse("2027-01-02T10:00:00+01:00");

    @Autowired
    private StandingsService standingsService;

    @Autowired
    private MatchService matchService;

    @Autowired
    private MatchEventService eventService;

    @Autowired
    private ScheduleService scheduleService;

    @Autowired
    private TournamentService tournamentService;

    @Autowired
    private UserService userService;

    @Autowired
    private PitchService pitchService;

    @Autowired
    private TeamService teamService;

    @Autowired
    private PlayerService playerService;

    private CurrentUser anna;
    private CurrentUser luca;
    private CurrentUser marco;
    private Tournament league;
    private List<MatchView> matches;
    private final Map<String, Player> playerOfTeam = new HashMap<>();

    // A league of three teams (Alpha, Beta, Gamma) with three matches, and one referee.
    @BeforeEach
    void createALeagueOfThreeTeams() {
        Long annaId = userService.registerOrganizer("anna@example.com", "secret-password", "Anna").getId();
        Long lucaId = userService.registerOrganizer("luca@example.com", "secret-password", "Luca").getId();
        Long marcoId = userService.createUserForOrganizer(annaId, "marco@example.com", "secret-password", "Marco", Role.REFEREE).getId();
        anna = new CurrentUser(annaId, Role.ORGANIZER);
        luca = new CurrentUser(lucaId, Role.ORGANIZER);
        marco = new CurrentUser(marcoId, Role.REFEREE);

        Pitch pitch = pitchService.create(annaId, "Pitch 1", "Campo Rigamonti");
        league = tournamentService.create(annaId, new TournamentRequest("Winter Cup", "LEAGUE", false, KICKOFF, null, null));
        tournamentService.choosePitch(annaId, league.getId(), pitch.getId());
        for (String name : List.of("Alpha", "Beta", "Gamma")) {
            Team team = teamService.create(annaId, name, null);
            playerOfTeam.put(name, playerService.add(anna, team.getId(), name + " Nine", 9));
            tournamentService.enterTeam(annaId, league.getId(), team.getId(), null);
        }
        matches = scheduleService.generate(annaId, league.getId());
    }

    @Test
    void showsEveryTeamOnZeroBeforeAnyMatchIsFinished() {
        List<StandingRow> table = standingsService.forOrganizer(anna.id(), league.getId());

        assertThat(table).extracting(StandingRow::teamName).containsExactly("Alpha", "Beta", "Gamma");
        assertThat(table).allSatisfy(row -> assertThat(row.played()).isZero());
    }

    @Test
    void countsOnlyTheMatchesThatAreFinished() {
        // Alpha beats Beta 2-0. The other two matches are not played.
        playMatch("Alpha", 2, "Beta", 0);

        List<StandingRow> table = standingsService.forOrganizer(anna.id(), league.getId());

        assertThat(table).extracting(StandingRow::teamName).containsExactly("Alpha", "Gamma", "Beta");
        assertThat(table.get(0).points()).isEqualTo(3);
        assertThat(table.get(0).goalsFor()).isEqualTo(2);
        assertThat(table.get(1).played()).isZero();
        assertThat(table.get(2).lost()).isEqualTo(1);
    }

    @Test
    void doesNotCountAMatchThatIsStillBeingPlayed() {
        MatchView view = matchOf("Alpha", "Beta");
        matchService.assignReferee(anna.id(), view.id(), marco.id());
        matchService.advance(marco, view.id(), MatchStatus.FIRST_HALF);
        goals(view.id(), "Alpha", 3);

        List<StandingRow> table = standingsService.forOrganizer(anna.id(), league.getId());

        assertThat(table).allSatisfy(row -> assertThat(row.played()).isZero());
    }

    @Test
    void countsTheWholeLeagueAndRanksTheTeams() {
        playMatch("Alpha", 2, "Beta", 0);
        playMatch("Beta", 1, "Gamma", 1);
        playMatch("Alpha", 0, "Gamma", 0);

        List<StandingRow> table = standingsService.forOrganizer(anna.id(), league.getId());

        assertThat(table).extracting(StandingRow::teamName).containsExactly("Alpha", "Gamma", "Beta");
        assertThat(table).extracting(StandingRow::points).containsExactly(4, 2, 1);
        assertThat(table.get(0).goalDifference()).isEqualTo(2);
        assertThat(table.get(2).goalDifference()).isEqualTo(-2);
    }

    @Test
    void countsAnOwnGoalForTheOtherTeam() {
        MatchView view = matchOf("Alpha", "Beta");
        matchService.assignReferee(anna.id(), view.id(), marco.id());
        matchService.advance(marco, view.id(), MatchStatus.FIRST_HALF);
        // A player of Alpha scores into his own goal, so Beta is ahead 1-0.
        eventService.record(marco, view.id(), new EventRequest("OWN_GOAL", playerOfTeam.get("Alpha").getId(), null, 20, null));
        matchService.advance(marco, view.id(), MatchStatus.HALF_TIME);
        matchService.advance(marco, view.id(), MatchStatus.SECOND_HALF);
        matchService.advance(marco, view.id(), MatchStatus.FINISHED);

        List<StandingRow> table = standingsService.forOrganizer(anna.id(), league.getId());

        assertThat(table.get(0).teamName()).isEqualTo("Beta");
        assertThat(table.get(0).goalsFor()).isEqualTo(1);
    }

    @Test
    void refusesAKnockoutBecauseItHasNoTable() {
        Tournament knockout = tournamentService.create(anna.id(),
                new TournamentRequest("Cup", "KNOCKOUT", false, KICKOFF, null, null));

        assertThatThrownBy(() -> standingsService.forOrganizer(anna.id(), knockout.getId()))
                .isInstanceOf(InvalidTournamentException.class);
    }

    @Test
    void doesNotShowTheTableToAnotherOrganizer() {
        assertThatThrownBy(() -> standingsService.forOrganizer(luca.id(), league.getId()))
                .isInstanceOf(TournamentNotFoundException.class);
    }

    // ---------- helpers ----------

    private MatchView matchOf(String first, String second) {
        return matches.stream()
                .filter(m -> List.of(m.homeTeam(), m.awayTeam()).containsAll(List.of(first, second)))
                .findFirst()
                .orElseThrow();
    }

    // Plays the match between two teams, and records the given number of goals for each of them.
    private void playMatch(String first, int firstGoals, String second, int secondGoals) {
        MatchView view = matchOf(first, second);
        matchService.assignReferee(anna.id(), view.id(), marco.id());
        matchService.advance(marco, view.id(), MatchStatus.FIRST_HALF);
        goals(view.id(), first, firstGoals);
        goals(view.id(), second, secondGoals);
        matchService.advance(marco, view.id(), MatchStatus.HALF_TIME);
        matchService.advance(marco, view.id(), MatchStatus.SECOND_HALF);
        matchService.advance(marco, view.id(), MatchStatus.FINISHED);
    }

    private void goals(Long matchId, String team, int count) {
        for (int i = 0; i < count; i++) {
            eventService.record(marco, matchId,
                    new EventRequest("GOAL", playerOfTeam.get(team).getId(), null, 10 + i, null));
        }
    }
}
