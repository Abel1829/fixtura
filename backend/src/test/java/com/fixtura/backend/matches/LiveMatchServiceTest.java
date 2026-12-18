package com.fixtura.backend.matches;

import com.fixtura.backend.identity.CurrentUser;
import com.fixtura.backend.identity.Role;
import com.fixtura.backend.identity.UserService;
import com.fixtura.backend.pitches.Pitch;
import com.fixtura.backend.pitches.PitchService;
import com.fixtura.backend.teams.Player;
import com.fixtura.backend.teams.PlayerInUseException;
import com.fixtura.backend.teams.PlayerService;
import com.fixtura.backend.teams.Team;
import com.fixtura.backend.teams.TeamService;
import com.fixtura.backend.tournaments.Tournament;
import com.fixtura.backend.tournaments.TournamentRequest;
import com.fixtura.backend.tournaments.TournamentService;
import com.fixtura.backend.tournaments.TournamentStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class LiveMatchServiceTest {

    private static final String PASSWORD = "secret-password";
    private static final OffsetDateTime KICKOFF = OffsetDateTime.parse("2027-01-02T10:00:00+01:00");

    @Autowired
    private MatchService matchService;

    @Autowired
    private MatchEventService eventService;

    @Autowired
    private ScheduleService scheduleService;

    @Autowired
    private MatchRepository matchRepository;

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
    private CurrentUser paolo;
    private Long marcoId;
    private Long paoloId;
    private Long giuliaId;
    private Pitch pitchOne;
    private Pitch pitchTwo;
    private int counter;

    // Red plays at home against Blue, in a league of two teams with one match.
    private Team red;
    private Team blue;
    private Player red9;
    private Player red10;
    private Player red11;
    private Player blue9;
    private Player blue10;
    private Tournament tournament;
    private Match match;

    @BeforeEach
    void createTheWorld() {
        Long annaId = userService.registerOrganizer("anna@example.com", PASSWORD, "Anna").getId();
        Long lucaId = userService.registerOrganizer("luca@example.com", PASSWORD, "Luca").getId();
        marcoId = userService.createUserForOrganizer(annaId, "marco@example.com", PASSWORD, "Marco", Role.REFEREE).getId();
        paoloId = userService.createUserForOrganizer(annaId, "paolo@example.com", PASSWORD, "Paolo", Role.REFEREE).getId();
        giuliaId = userService.createUserForOrganizer(lucaId, "giulia@example.com", PASSWORD, "Giulia", Role.REFEREE).getId();
        anna = new CurrentUser(annaId, Role.ORGANIZER);
        luca = new CurrentUser(lucaId, Role.ORGANIZER);
        marco = new CurrentUser(marcoId, Role.REFEREE);
        paolo = new CurrentUser(paoloId, Role.REFEREE);

        pitchOne = pitchService.create(annaId, "Pitch 1", "Campo Rigamonti");
        pitchTwo = pitchService.create(annaId, "Pitch 2", "Campo Rigamonti");

        red = teamService.create(annaId, "Red Lions", null);
        blue = teamService.create(annaId, "Blue Wolves", null);
        red9 = playerService.add(anna, red.getId(), "Red Nine", 9);
        red10 = playerService.add(anna, red.getId(), "Red Ten", 10);
        red11 = playerService.add(anna, red.getId(), "Red Eleven", 11);
        blue9 = playerService.add(anna, blue.getId(), "Blue Nine", 9);
        blue10 = playerService.add(anna, blue.getId(), "Blue Ten", 10);

        tournament = tournamentService.create(annaId, new TournamentRequest("Winter Cup", "LEAGUE", false, KICKOFF, null, null));
        tournamentService.choosePitch(annaId, tournament.getId(), pitchOne.getId());
        tournamentService.enterTeam(annaId, tournament.getId(), red.getId(), null);
        tournamentService.enterTeam(annaId, tournament.getId(), blue.getId(), null);
        scheduleService.generate(annaId, tournament.getId());
        match = matchRepository.findByTournamentIdOrderByStartsAtAscIdAsc(tournament.getId()).get(0);
    }

    // ---------- the referee ----------

    @Test
    void assignsARefereeOfTheOrganizer() {
        MatchView view = matchService.assignReferee(anna.id(), match.getId(), marcoId);

        assertThat(view.refereeId()).isEqualTo(marcoId);
        assertThat(matchService.listForReferee(marcoId)).hasSize(1);
        assertThat(matchService.listForReferee(paoloId)).isEmpty();
    }

    @Test
    void refusesARefereeWhoDoesNotExistWhoBelongsToAnotherOrganizerOrWhoIsNotAReferee() {
        assertThatThrownBy(() -> matchService.assignReferee(anna.id(), match.getId(), 999_999L))
                .isInstanceOf(InvalidMatchException.class);
        assertThatThrownBy(() -> matchService.assignReferee(anna.id(), match.getId(), giuliaId))
                .isInstanceOf(InvalidMatchException.class);
        assertThatThrownBy(() -> matchService.assignReferee(anna.id(), match.getId(), anna.id()))
                .isInstanceOf(InvalidMatchException.class);
        assertThatThrownBy(() -> matchService.assignReferee(anna.id(), match.getId(), null))
                .isInstanceOf(InvalidMatchException.class);
    }

    @Test
    void refusesTheSameRefereeInTwoMatchesAtTheSameTime() {
        Match other = secondMatch(KICKOFF);
        matchService.assignReferee(anna.id(), match.getId(), marcoId);

        assertThatThrownBy(() -> matchService.assignReferee(anna.id(), other.getId(), marcoId))
                .isInstanceOf(RefereeBusyException.class);
    }

    @Test
    void allowsTheSameRefereeInTwoMatchesAtDifferentTimes() {
        Match other = secondMatch(KICKOFF.plusDays(1));
        matchService.assignReferee(anna.id(), match.getId(), marcoId);

        assertThat(matchService.assignReferee(anna.id(), other.getId(), marcoId).refereeId()).isEqualTo(marcoId);
    }

    @Test
    void refusesToChangeTheRefereeOnceTheMatchHasStarted() {
        matchService.assignReferee(anna.id(), match.getId(), marcoId);
        matchService.advance(marco, match.getId(), MatchStatus.FIRST_HALF);

        assertThatThrownBy(() -> matchService.assignReferee(anna.id(), match.getId(), paoloId))
                .isInstanceOf(InvalidMatchStateException.class);
    }

    @Test
    void doesNotShowTheMatchToAnotherOrganizerOrToAnotherReferee() {
        matchService.assignReferee(anna.id(), match.getId(), marcoId);

        assertThatThrownBy(() -> matchService.assignReferee(luca.id(), match.getId(), giuliaId))
                .isInstanceOf(MatchNotFoundException.class);
        assertThatThrownBy(() -> eventService.details(luca, match.getId()))
                .isInstanceOf(MatchNotFoundException.class);
        assertThatThrownBy(() -> eventService.details(paolo, match.getId()))
                .isInstanceOf(MatchNotFoundException.class);
        assertThat(eventService.details(anna, match.getId()).match().refereeId()).isEqualTo(marcoId);
        assertThat(eventService.details(marco, match.getId())).isNotNull();
    }

    // ---------- the five statuses ----------

    @Test
    void goesThroughTheFiveStatusesInOrder() {
        matchService.assignReferee(anna.id(), match.getId(), marcoId);

        assertThat(statusOfMatch()).isEqualTo("SCHEDULED");
        matchService.advance(marco, match.getId(), MatchStatus.FIRST_HALF);
        assertThat(statusOfMatch()).isEqualTo("FIRST_HALF");
        matchService.advance(marco, match.getId(), MatchStatus.HALF_TIME);
        assertThat(statusOfMatch()).isEqualTo("HALF_TIME");
        matchService.advance(marco, match.getId(), MatchStatus.SECOND_HALF);
        assertThat(statusOfMatch()).isEqualTo("SECOND_HALF");
        matchService.advance(marco, match.getId(), MatchStatus.FINISHED);
        assertThat(statusOfMatch()).isEqualTo("FINISHED");
        assertThat(matchRepository.findById(match.getId()).orElseThrow().getFinishedAt()).isNotNull();
    }

    @Test
    void refusesToSkipRepeatOrUndoAStatus() {
        matchService.assignReferee(anna.id(), match.getId(), marcoId);

        assertThatThrownBy(() -> matchService.advance(marco, match.getId(), MatchStatus.FINISHED))
                .isInstanceOf(InvalidMatchStateException.class);
        matchService.advance(marco, match.getId(), MatchStatus.FIRST_HALF);
        assertThatThrownBy(() -> matchService.advance(marco, match.getId(), MatchStatus.FIRST_HALF))
                .isInstanceOf(InvalidMatchStateException.class);
        assertThatThrownBy(() -> matchService.advance(marco, match.getId(), MatchStatus.SECOND_HALF))
                .isInstanceOf(InvalidMatchStateException.class);
    }

    @Test
    void refusesAnyChangeOfStatusAfterTheMatchIsFinished() {
        playWholeMatch();

        assertThatThrownBy(() -> matchService.advance(marco, match.getId(), MatchStatus.FIRST_HALF))
                .isInstanceOf(InvalidMatchStateException.class);
    }

    @Test
    void letsOnlyTheRefereeOfTheMatchMoveItAndNotTheOrganizer() {
        matchService.assignReferee(anna.id(), match.getId(), marcoId);

        assertThatThrownBy(() -> matchService.advance(anna, match.getId(), MatchStatus.FIRST_HALF))
                .isInstanceOf(MatchNotFoundException.class);
        assertThatThrownBy(() -> matchService.advance(paolo, match.getId(), MatchStatus.FIRST_HALF))
                .isInstanceOf(MatchNotFoundException.class);
    }

    @Test
    void finishesTheTournamentWhenItsLastMatchIsFinished() {
        playWholeMatch();

        assertThat(tournamentService.get(anna.id(), tournament.getId()).getStatus()).isEqualTo(TournamentStatus.FINISHED);
    }

    @Test
    void keepsTheTournamentRunningWhileOtherMatchesAreNotFinished() {
        Tournament threeTeams = tournamentService.create(anna.id(),
                new TournamentRequest("Spring Cup", "LEAGUE", false, KICKOFF.plusDays(10), null, null));
        tournamentService.choosePitch(anna.id(), threeTeams.getId(), pitchTwo.getId());
        for (int i = 0; i < 3; i++) {
            counter++;
            Team team = teamService.create(anna.id(), "Spring Team " + counter, null);
            tournamentService.enterTeam(anna.id(), threeTeams.getId(), team.getId(), null);
        }
        scheduleService.generate(anna.id(), threeTeams.getId());
        Match first = matchRepository.findByTournamentIdOrderByStartsAtAscIdAsc(threeTeams.getId()).get(0);
        matchService.assignReferee(anna.id(), first.getId(), marcoId);

        matchService.advance(marco, first.getId(), MatchStatus.FIRST_HALF);
        matchService.advance(marco, first.getId(), MatchStatus.HALF_TIME);
        matchService.advance(marco, first.getId(), MatchStatus.SECOND_HALF);
        matchService.advance(marco, first.getId(), MatchStatus.FINISHED);

        assertThat(tournamentService.get(anna.id(), threeTeams.getId()).getStatus()).isEqualTo(TournamentStatus.RUNNING);
    }

    @Test
    void doesNotStartAMatchWhoseTeamsAreNotKnownYet() {
        Tournament cup = tournamentService.create(anna.id(),
                new TournamentRequest("Cup", "KNOCKOUT", false, KICKOFF.plusDays(20), null, null));
        tournamentService.choosePitch(anna.id(), cup.getId(), pitchTwo.getId());
        for (int i = 0; i < 4; i++) {
            counter++;
            Team team = teamService.create(anna.id(), "Cup Team " + counter, null);
            tournamentService.enterTeam(anna.id(), cup.getId(), team.getId(), null);
        }
        scheduleService.generate(anna.id(), cup.getId());
        // two matches in the first round and the final, which is the last one in time
        Match finalMatch = matchRepository.findByTournamentIdOrderByStartsAtAscIdAsc(cup.getId()).get(2);
        matchService.assignReferee(anna.id(), finalMatch.getId(), marcoId);

        assertThatThrownBy(() -> matchService.advance(marco, finalMatch.getId(), MatchStatus.FIRST_HALF))
                .isInstanceOf(InvalidMatchStateException.class);

        MatchDetails details = eventService.details(anna, finalMatch.getId());
        assertThat(details.match().homeTeam()).isNull();
        assertThat(details.homeScore()).isZero();
        assertThat(details.awayScore()).isZero();
        assertThat(details.events()).isEmpty();
    }

    // ---------- the events and the score ----------

    @Test
    void countsTheGoalsOfBothTeams() {
        startMatch();

        record("GOAL", red9, null, 12);
        record("GOAL", red10, null, 30);
        record("GOAL", blue9, null, 55);

        MatchDetails details = eventService.details(marco, match.getId());
        assertThat(details.homeScore()).isEqualTo(2);
        assertThat(details.awayScore()).isEqualTo(1);
        assertThat(details.events()).hasSize(3);
    }

    @Test
    void countsAnOwnGoalForTheOtherTeam() {
        startMatch();

        record("OWN_GOAL", red9, null, 40);

        MatchDetails details = eventService.details(marco, match.getId());
        assertThat(details.homeScore()).isEqualTo(0);
        assertThat(details.awayScore()).isEqualTo(1);
    }

    @Test
    void doesNotCountCardsAndSubstitutionsInTheScore() {
        startMatch();

        record("YELLOW_CARD", red9, null, 10);
        record("RED_CARD", blue9, null, 20);
        record("SUBSTITUTION", red10, red11, 60);

        MatchDetails details = eventService.details(marco, match.getId());
        assertThat(details.homeScore()).isEqualTo(0);
        assertThat(details.awayScore()).isEqualTo(0);
        assertThat(details.events()).hasSize(3);
    }

    @Test
    void showsTheEventsInTheOrderOfTheMinuteWithTheNamesOfThePlayers() {
        startMatch();
        record("GOAL", red9, null, 70);
        record("YELLOW_CARD", blue9, null, 10);

        List<EventView> events = eventService.details(marco, match.getId()).events();

        assertThat(events).extracting(EventView::minute).containsExactly(10, 70);
        assertThat(events.get(0).playerName()).isEqualTo("Blue Nine");
        assertThat(events.get(0).type()).isEqualTo("YELLOW_CARD");
    }

    @Test
    void refusesEventsWhenTheBallIsNotInPlay() {
        matchService.assignReferee(anna.id(), match.getId(), marcoId);

        assertThatThrownBy(() -> record("GOAL", red9, null, 1)).isInstanceOf(MatchNotInPlayException.class);

        matchService.advance(marco, match.getId(), MatchStatus.FIRST_HALF);
        record("GOAL", red9, null, 10);

        matchService.advance(marco, match.getId(), MatchStatus.HALF_TIME);
        assertThatThrownBy(() -> record("GOAL", red9, null, 46)).isInstanceOf(MatchNotInPlayException.class);

        matchService.advance(marco, match.getId(), MatchStatus.SECOND_HALF);
        record("GOAL", red9, null, 50);

        matchService.advance(marco, match.getId(), MatchStatus.FINISHED);
        assertThatThrownBy(() -> record("GOAL", red9, null, 91)).isInstanceOf(MatchNotInPlayException.class);
    }

    @Test
    void refusesAPlayerWhoDoesNotPlayInTheMatchAndAnUnknownPlayer() {
        Team green = teamService.create(anna.id(), "Green Eagles", null);
        Player outsider = playerService.add(anna, green.getId(), "Green Nine", 9);
        startMatch();

        assertThatThrownBy(() -> record("GOAL", outsider, null, 10)).isInstanceOf(InvalidEventException.class);
        assertThatThrownBy(() -> eventService.record(marco, match.getId(), new EventRequest("GOAL", 999_999L, null, 10, null)))
                .isInstanceOf(InvalidEventException.class);
        assertThatThrownBy(() -> eventService.record(marco, match.getId(), new EventRequest("GOAL", null, null, 10, null)))
                .isInstanceOf(InvalidEventException.class);
    }

    @Test
    void refusesATypeThatDoesNotExistAndAMinuteOutsideTheRange() {
        startMatch();

        assertThatThrownBy(() -> eventService.record(marco, match.getId(),
                new EventRequest("PENALTY", red9.getId(), null, 10, null))).isInstanceOf(InvalidEventException.class);
        assertThatThrownBy(() -> eventService.record(marco, match.getId(),
                new EventRequest(null, red9.getId(), null, 10, null))).isInstanceOf(InvalidEventException.class);
        assertThatThrownBy(() -> eventService.record(marco, match.getId(),
                new EventRequest("GOAL", red9.getId(), null, 131, null))).isInstanceOf(InvalidEventException.class);
        assertThatThrownBy(() -> eventService.record(marco, match.getId(),
                new EventRequest("GOAL", red9.getId(), null, -1, null))).isInstanceOf(InvalidEventException.class);
        assertThatThrownBy(() -> eventService.record(marco, match.getId(),
                new EventRequest("GOAL", red9.getId(), null, null, null))).isInstanceOf(InvalidEventException.class);
        assertThatThrownBy(() -> eventService.record(marco, match.getId(),
                new EventRequest("GOAL", red9.getId(), null, 90, 31))).isInstanceOf(InvalidEventException.class);
    }

    @Test
    void needsTwoDifferentPlayersOfTheSameTeamForASubstitution() {
        startMatch();

        assertThatThrownBy(() -> record("SUBSTITUTION", red9, null, 60)).isInstanceOf(InvalidEventException.class);
        assertThatThrownBy(() -> record("SUBSTITUTION", red9, red9, 60)).isInstanceOf(InvalidEventException.class);
        assertThatThrownBy(() -> record("SUBSTITUTION", red9, blue9, 60)).isInstanceOf(InvalidEventException.class);
        record("SUBSTITUTION", red9, red10, 60);
    }

    @Test
    void doesNotLetASubstitutedPlayerTakePartAgain() {
        startMatch();
        record("SUBSTITUTION", red9, red10, 60);

        assertThatThrownBy(() -> record("GOAL", red9, null, 70)).isInstanceOf(InvalidEventException.class);
        assertThatThrownBy(() -> record("SUBSTITUTION", red11, red9, 75)).isInstanceOf(InvalidEventException.class);
        record("GOAL", red10, null, 70);
    }

    @Test
    void sendsAPlayerOffWithASecondYellowCard() {
        startMatch();

        record("YELLOW_CARD", red9, null, 20);
        record("YELLOW_CARD", red9, null, 40);

        List<EventView> events = eventService.details(marco, match.getId()).events();
        assertThat(events).extracting(EventView::type).containsExactly("YELLOW_CARD", "YELLOW_CARD", "RED_CARD");
        assertThatThrownBy(() -> record("GOAL", red9, null, 50)).isInstanceOf(InvalidEventException.class);
    }

    @Test
    void doesNotLetAPlayerWhoWasSentOffTakePartAgain() {
        startMatch();
        record("RED_CARD", blue9, null, 30);

        assertThatThrownBy(() -> record("GOAL", blue9, null, 40)).isInstanceOf(InvalidEventException.class);
        record("GOAL", blue10, null, 40);
    }

    @Test
    void letsTheRefereeTakeAwayAnEventThatWasEnteredByMistake() {
        startMatch();
        record("GOAL", red9, null, 12);
        Long eventId = eventService.details(marco, match.getId()).events().get(0).id();

        eventService.remove(marco, match.getId(), eventId);

        MatchDetails details = eventService.details(marco, match.getId());
        assertThat(details.homeScore()).isEqualTo(0);
        assertThat(details.events()).isEmpty();
        assertThatThrownBy(() -> eventService.remove(marco, match.getId(), eventId))
                .isInstanceOf(EventNotFoundException.class);
    }

    @Test
    void refusesToTakeAwayAnEventWhenTheBallIsNotInPlay() {
        startMatch();
        record("GOAL", red9, null, 12);
        Long eventId = eventService.details(marco, match.getId()).events().get(0).id();
        matchService.advance(marco, match.getId(), MatchStatus.HALF_TIME);

        assertThatThrownBy(() -> eventService.remove(marco, match.getId(), eventId))
                .isInstanceOf(MatchNotInPlayException.class);
    }

    @Test
    void doesNotLetTheOrganizerOrAnotherRefereeRecordEvents() {
        startMatch();

        assertThatThrownBy(() -> eventService.record(anna, match.getId(),
                new EventRequest("GOAL", red9.getId(), null, 10, null))).isInstanceOf(MatchNotFoundException.class);
        assertThatThrownBy(() -> eventService.record(paolo, match.getId(),
                new EventRequest("GOAL", red9.getId(), null, 10, null))).isInstanceOf(MatchNotFoundException.class);
    }

    @Test
    void refusesToDeleteAPlayerWhoHasEventsInAMatch() {
        startMatch();
        record("GOAL", red9, null, 12);

        assertThatThrownBy(() -> playerService.delete(anna, red.getId(), red9.getId()))
                .isInstanceOf(PlayerInUseException.class);
    }

    // ---------- helpers ----------

    // The referee is assigned and the match is in the first half.
    private void startMatch() {
        matchService.assignReferee(anna.id(), match.getId(), marcoId);
        matchService.advance(marco, match.getId(), MatchStatus.FIRST_HALF);
    }

    private void playWholeMatch() {
        startMatch();
        matchService.advance(marco, match.getId(), MatchStatus.HALF_TIME);
        matchService.advance(marco, match.getId(), MatchStatus.SECOND_HALF);
        matchService.advance(marco, match.getId(), MatchStatus.FINISHED);
    }

    private void record(String type, Player player, Player other, int minute) {
        eventService.record(marco, match.getId(),
                new EventRequest(type, player.getId(), other == null ? null : other.getId(), minute, null));
    }

    private String statusOfMatch() {
        return eventService.details(marco, match.getId()).match().status();
    }

    // A match of another tournament, in a league of two teams on the second pitch, at the given time.
    private Match secondMatch(OffsetDateTime kickoff) {
        Tournament other = tournamentService.create(anna.id(),
                new TournamentRequest("Other Cup " + (++counter), "LEAGUE", false, kickoff, null, null));
        tournamentService.choosePitch(anna.id(), other.getId(), pitchTwo.getId());
        for (int i = 0; i < 2; i++) {
            counter++;
            Team team = teamService.create(anna.id(), "Other Team " + counter, null);
            tournamentService.enterTeam(anna.id(), other.getId(), team.getId(), null);
        }
        scheduleService.generate(anna.id(), other.getId());
        return matchRepository.findByTournamentIdOrderByStartsAtAscIdAsc(other.getId()).get(0);
    }
}
