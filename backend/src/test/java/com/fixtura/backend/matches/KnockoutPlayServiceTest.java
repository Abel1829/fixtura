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
import com.fixtura.backend.tournaments.Tournament;
import com.fixtura.backend.tournaments.TournamentRequest;
import com.fixtura.backend.tournaments.TournamentService;
import com.fixtura.backend.tournaments.TournamentStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// A knockout is played to the end: the winners move forward, level matches go to penalties, and the final
// makes the tournament finished.
@SpringBootTest
@Transactional
class KnockoutPlayServiceTest {

    private static final OffsetDateTime KICKOFF = OffsetDateTime.parse("2027-01-02T10:00:00+01:00");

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
    private CurrentUser marco;
    private Pitch pitch;
    private final Map<String, Player> playerOfTeam = new HashMap<>();

    @BeforeEach
    void createAnOrganizerAndAReferee() {
        Long annaId = userService.registerOrganizer("anna@example.com", "secret-password", "Anna").getId();
        Long marcoId = userService.createUserForOrganizer(annaId, "marco@example.com", "secret-password", "Marco", Role.REFEREE).getId();
        anna = new CurrentUser(annaId, Role.ORGANIZER);
        marco = new CurrentUser(marcoId, Role.REFEREE);
        pitch = pitchService.create(annaId, "Pitch 1", "Campo Rigamonti");
    }

    // ---------- the winner goes to the next match ----------

    @Test
    void sendsTheWinnerOfEachMatchToTheRightPlaceOfTheNextMatch() {
        Tournament cup = knockout("Cup", 4, KICKOFF);

        // The first match is Team 1 against Team 4, and the home team wins.
        play(nextPlayable(cup), 2, 0, null, null);
        // The second match is Team 2 against Team 3, and the away team wins.
        play(nextPlayable(cup), 0, 1, null, null);

        MatchView finalMatch = last(cup);
        assertThat(finalMatch.homeTeam()).isEqualTo("Team 1");
        assertThat(finalMatch.awayTeam()).isEqualTo("Team 3");
    }

    @Test
    void doesNotLetTheFinalStartBeforeBothSemiFinalsAreFinished() {
        Tournament cup = knockout("Cup", 4, KICKOFF);
        MatchView finalMatch = last(cup);
        matchService.assignReferee(anna.id(), finalMatch.id(), marco.id());

        assertThatThrownBy(() -> matchService.advance(marco, finalMatch.id(), MatchStatus.FIRST_HALF))
                .isInstanceOf(InvalidMatchStateException.class);
    }

    @Test
    void keepsTheTournamentRunningUntilTheFinalIsFinished() {
        Tournament cup = knockout("Cup", 4, KICKOFF);

        play(nextPlayable(cup), 1, 0, null, null);
        play(nextPlayable(cup), 1, 0, null, null);
        assertThat(statusOf(cup)).isEqualTo(TournamentStatus.RUNNING);

        play(nextPlayable(cup), 3, 1, null, null);
        assertThat(statusOf(cup)).isEqualTo(TournamentStatus.FINISHED);
    }

    // ---------- penalties ----------

    @Test
    void doesNotLetALevelMatchEndWithoutAPenaltyShootOut() {
        Tournament cup = knockout("Cup", 2, KICKOFF);
        MatchView match = nextPlayable(cup);
        toTheSecondHalf(match);
        goals(match.id(), "Team 1", 1);
        goals(match.id(), "Team 2", 1);

        assertThatThrownBy(() -> matchService.advance(marco, match.id(), MatchStatus.FINISHED))
                .isInstanceOf(InvalidMatchStateException.class);

        matchService.recordPenalties(marco, match.id(), 4, 3);
        matchService.advance(marco, match.id(), MatchStatus.FINISHED);

        MatchView finished = last(cup);
        assertThat(finished.status()).isEqualTo("FINISHED");
        assertThat(finished.homePenalties()).isEqualTo(4);
        assertThat(finished.awayPenalties()).isEqualTo(3);
        assertThat(statusOf(cup)).isEqualTo(TournamentStatus.FINISHED);
    }

    @Test
    void sendsTheAwayTeamForwardWhenItWinsOnPenalties() {
        Tournament cup = knockout("Cup", 4, KICKOFF);

        // Team 1 against Team 4 is level, and Team 4 wins the shoot-out.
        play(nextPlayable(cup), 1, 1, 2, 4);

        // The winner of the first match goes to the home place of the final.
        assertThat(last(cup).homeTeam()).isEqualTo("Team 4");
        assertThat(last(cup).awayTeam()).isNull();
    }

    @Test
    void refusesPenaltiesThatAreNotValid() {
        Tournament cup = knockout("Cup", 2, KICKOFF);
        MatchView match = nextPlayable(cup);
        toTheSecondHalf(match);
        goals(match.id(), "Team 1", 1);
        goals(match.id(), "Team 2", 1);

        assertThatThrownBy(() -> matchService.recordPenalties(marco, match.id(), 3, 3)).isInstanceOf(InvalidMatchException.class);
        assertThatThrownBy(() -> matchService.recordPenalties(marco, match.id(), -1, 3)).isInstanceOf(InvalidMatchException.class);
        assertThatThrownBy(() -> matchService.recordPenalties(marco, match.id(), 31, 3)).isInstanceOf(InvalidMatchException.class);
        assertThatThrownBy(() -> matchService.recordPenalties(marco, match.id(), null, 3)).isInstanceOf(InvalidMatchException.class);
    }

    @Test
    void refusesPenaltiesWhenTheMatchIsNotLevel() {
        Tournament cup = knockout("Cup", 2, KICKOFF);
        MatchView match = nextPlayable(cup);
        toTheSecondHalf(match);
        goals(match.id(), "Team 1", 2);
        goals(match.id(), "Team 2", 1);

        assertThatThrownBy(() -> matchService.recordPenalties(marco, match.id(), 4, 3))
                .isInstanceOf(InvalidMatchStateException.class);
    }

    @Test
    void refusesPenaltiesBeforeTheSecondHalf() {
        Tournament cup = knockout("Cup", 2, KICKOFF);
        MatchView match = nextPlayable(cup);
        matchService.assignReferee(anna.id(), match.id(), marco.id());
        matchService.advance(marco, match.id(), MatchStatus.FIRST_HALF);

        assertThatThrownBy(() -> matchService.recordPenalties(marco, match.id(), 4, 3))
                .isInstanceOf(InvalidMatchStateException.class);
    }

    @Test
    void refusesPenaltiesInALeague() {
        Tournament league = tournamentService.create(anna.id(),
                new TournamentRequest("League", "LEAGUE", false, KICKOFF.plusDays(30), null, null));
        tournamentService.choosePitch(anna.id(), league.getId(), pitch.getId());
        for (String name : List.of("League A", "League B")) {
            Team team = teamService.create(anna.id(), name, null);
            tournamentService.enterTeam(anna.id(), league.getId(), team.getId(), null);
        }
        MatchView match = scheduleService.generate(anna.id(), league.getId()).get(0);
        matchService.assignReferee(anna.id(), match.id(), marco.id());

        assertThatThrownBy(() -> matchService.recordPenalties(marco, match.id(), 4, 3))
                .isInstanceOf(InvalidMatchException.class);
    }

    @Test
    void forgetsOldPenaltiesWhenAGoalIsScoredAfterwards() {
        Tournament cup = knockout("Cup", 2, KICKOFF);
        MatchView match = nextPlayable(cup);
        toTheSecondHalf(match);
        goals(match.id(), "Team 1", 1);
        goals(match.id(), "Team 2", 1);
        matchService.recordPenalties(marco, match.id(), 3, 2);

        // A goal in the last minute makes the match not level. The penalties do not count any more.
        goals(match.id(), "Team 2", 1);
        matchService.advance(marco, match.id(), MatchStatus.FINISHED);

        MatchView finished = last(cup);
        assertThat(finished.homePenalties()).isNull();
        assertThat(finished.awayPenalties()).isNull();
        assertThat(statusOf(cup)).isEqualTo(TournamentStatus.FINISHED);
    }

    // ---------- a whole knockout, with byes ----------

    @ParameterizedTest
    @ValueSource(ints = {2, 3, 4, 5, 6, 8, 13})
    void playsAKnockoutOfAnySizeToTheEnd(int teams) {
        Tournament cup = knockout("Cup " + teams, teams, KICKOFF);

        int played = 0;
        Optional<MatchView> next = playable(cup);
        while (next.isPresent()) {
            play(next.get(), 1, 0, null, null);
            played++;
            next = playable(cup);
        }

        // Every match is played exactly once, and the tournament is finished.
        assertThat(played).isEqualTo(teams - 1);
        List<MatchView> all = scheduleService.list(anna.id(), cup.getId());
        assertThat(all).allSatisfy(match -> {
            assertThat(match.status()).isEqualTo("FINISHED");
            assertThat(match.homeTeam()).isNotNull();
            assertThat(match.awayTeam()).isNotNull();
        });
        assertThat(statusOf(cup)).isEqualTo(TournamentStatus.FINISHED);
    }

    // ---------- helpers ----------

    // A knockout in the draft state with the given number of teams, scheduled on one pitch,
    // so that the matches are played one after another and one referee can do them all.
    private Tournament knockout(String name, int teamCount, OffsetDateTime kickoff) {
        Tournament cup = tournamentService.create(anna.id(), new TournamentRequest(name, "KNOCKOUT", false, kickoff, null, null));
        tournamentService.choosePitch(anna.id(), cup.getId(), pitch.getId());
        for (int i = 1; i <= teamCount; i++) {
            String teamName = "Team " + i;
            Team team = teamService.create(anna.id(), teamName, null);
            playerOfTeam.put(teamName, playerService.add(anna, team.getId(), teamName + " Nine", 9));
            tournamentService.enterTeam(anna.id(), cup.getId(), team.getId(), null);
        }
        scheduleService.generate(anna.id(), cup.getId());
        return cup;
    }

    private Optional<MatchView> playable(Tournament cup) {
        return scheduleService.list(anna.id(), cup.getId()).stream()
                .filter(match -> match.status().equals("SCHEDULED") && match.homeTeam() != null && match.awayTeam() != null)
                .findFirst();
    }

    private MatchView nextPlayable(Tournament cup) {
        return playable(cup).orElseThrow();
    }

    private MatchView last(Tournament cup) {
        List<MatchView> all = scheduleService.list(anna.id(), cup.getId());
        return all.get(all.size() - 1);
    }

    private TournamentStatus statusOf(Tournament cup) {
        return tournamentService.get(anna.id(), cup.getId()).getStatus();
    }

    private void toTheSecondHalf(MatchView match) {
        matchService.assignReferee(anna.id(), match.id(), marco.id());
        matchService.advance(marco, match.id(), MatchStatus.FIRST_HALF);
        matchService.advance(marco, match.id(), MatchStatus.HALF_TIME);
        matchService.advance(marco, match.id(), MatchStatus.SECOND_HALF);
    }

    // Plays a whole match. The penalties are only recorded when they are given.
    private void play(MatchView match, int homeGoals, int awayGoals, Integer homePenalties, Integer awayPenalties) {
        matchService.assignReferee(anna.id(), match.id(), marco.id());
        matchService.advance(marco, match.id(), MatchStatus.FIRST_HALF);
        goals(match.id(), match.homeTeam(), homeGoals);
        goals(match.id(), match.awayTeam(), awayGoals);
        matchService.advance(marco, match.id(), MatchStatus.HALF_TIME);
        matchService.advance(marco, match.id(), MatchStatus.SECOND_HALF);
        if (homePenalties != null) {
            matchService.recordPenalties(marco, match.id(), homePenalties, awayPenalties);
        }
        matchService.advance(marco, match.id(), MatchStatus.FINISHED);
    }

    private void goals(Long matchId, String team, int count) {
        for (int i = 0; i < count; i++) {
            eventService.record(marco, matchId,
                    new EventRequest("GOAL", playerOfTeam.get(team).getId(), null, 10 + i, null));
        }
    }
}
