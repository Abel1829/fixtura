package com.fixtura.backend.matches;

import com.fixtura.backend.identity.UserService;
import com.fixtura.backend.pitches.Pitch;
import com.fixtura.backend.pitches.PitchService;
import com.fixtura.backend.teams.Team;
import com.fixtura.backend.teams.TeamService;
import com.fixtura.backend.tournaments.InvalidTournamentException;
import com.fixtura.backend.tournaments.Tournament;
import com.fixtura.backend.tournaments.TournamentLockedException;
import com.fixtura.backend.tournaments.TournamentNotFoundException;
import com.fixtura.backend.tournaments.TournamentRequest;
import com.fixtura.backend.tournaments.TournamentService;
import com.fixtura.backend.tournaments.TournamentStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class ScheduleServiceTest {

    private static final OffsetDateTime KICKOFF = OffsetDateTime.parse("2027-01-02T10:00:00+01:00");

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

    private Long anna;
    private Long luca;
    private Pitch pitchOne;
    private Pitch pitchTwo;
    private int teamCounter;

    @BeforeEach
    void createPeopleAndPitches() {
        anna = userService.registerOrganizer("anna@example.com", "secret-password", "Anna").getId();
        luca = userService.registerOrganizer("luca@example.com", "secret-password", "Luca").getId();
        pitchOne = pitchService.create(anna, "Pitch 1", "Campo Rigamonti");
        pitchTwo = pitchService.create(anna, "Pitch 2", "Campo Rigamonti");
    }

    @Test
    void makesAllTheMatchesOfASingleLeagueAndStartsTheTournament() {
        Tournament tournament = readyTournament("Winter Cup", "LEAGUE", false, KICKOFF, 4, pitchOne, pitchTwo);

        List<MatchView> matches = scheduleService.generate(anna, tournament.getId());

        assertThat(matches).hasSize(6);
        assertThat(matches).extracting(MatchView::round).containsExactly(1, 1, 2, 2, 3, 3);
        assertThat(matches.get(0).startsAt()).isEqualTo(KICKOFF);
        assertThat(matches.get(0).status()).isEqualTo("SCHEDULED");
        assertThat(matches).allSatisfy(match -> {
            assertThat(match.homeTeam()).startsWith("Team ");
            assertThat(match.awayTeam()).startsWith("Team ");
            assertThat(match.pitchName()).startsWith("Pitch ");
            assertThat(match.endsAt()).isEqualTo(match.startsAt().plusMinutes(90));
        });
        assertThat(tournamentService.get(anna, tournament.getId()).getStatus()).isEqualTo(TournamentStatus.RUNNING);
    }

    @Test
    void makesTwiceAsManyMatchesInADoubleRound() {
        Tournament tournament = readyTournament("Winter Cup", "LEAGUE", true, KICKOFF, 4, pitchOne, pitchTwo);

        assertThat(scheduleService.generate(anna, tournament.getId())).hasSize(12);
    }

    @Test
    void letsEveryTeamRestOnceWhenTheNumberOfTeamsIsOdd() {
        Tournament tournament = readyTournament("Winter Cup", "LEAGUE", false, KICKOFF, 5, pitchOne, pitchTwo);

        List<MatchView> matches = scheduleService.generate(anna, tournament.getId());

        assertThat(matches).hasSize(10);
        Set<String> teamsInRoundOne = new HashSet<>();
        matches.stream().filter(match -> match.round() == 1).forEach(match -> {
            teamsInRoundOne.add(match.homeTeam());
            teamsInRoundOne.add(match.awayTeam());
        });
        assertThat(teamsInRoundOne).hasSize(4);
    }

    @Test
    void neverPutsATeamInTwoMatchesAtTheSameTime() {
        Tournament tournament = readyTournament("Winter Cup", "LEAGUE", true, KICKOFF, 6, pitchOne, pitchTwo);

        List<MatchView> matches = scheduleService.generate(anna, tournament.getId());

        for (int i = 0; i < matches.size(); i++) {
            for (int j = i + 1; j < matches.size(); j++) {
                MatchView first = matches.get(i);
                MatchView second = matches.get(j);
                if (first.startsAt().isBefore(second.endsAt()) && second.startsAt().isBefore(first.endsAt())) {
                    assertThat(Set.of(first.homeTeam(), first.awayTeam()))
                            .doesNotContain(second.homeTeam(), second.awayTeam());
                    assertThat(first.pitchId()).isNotEqualTo(second.pitchId());
                }
            }
        }
    }

    @Test
    void listsTheMatchesInTheOrderOfTheirStartTime() {
        Tournament tournament = readyTournament("Winter Cup", "LEAGUE", false, KICKOFF, 4, pitchOne);
        scheduleService.generate(anna, tournament.getId());

        List<MatchView> listed = scheduleService.list(anna, tournament.getId());

        assertThat(listed).hasSize(6);
        assertThat(listed).extracting(MatchView::startsAt).isSorted();
    }

    @Test
    void refusesALeagueWithFewerThanTwoTeams() {
        Tournament tournament = readyTournament("Winter Cup", "LEAGUE", false, KICKOFF, 1, pitchOne);

        assertThatThrownBy(() -> scheduleService.generate(anna, tournament.getId()))
                .isInstanceOf(InvalidTournamentException.class)
                .hasMessage("A league needs at least 2 teams");
    }

    @Test
    void refusesATournamentWithoutPitches() {
        Tournament tournament = readyTournament("Winter Cup", "LEAGUE", false, KICKOFF, 4);

        assertThatThrownBy(() -> scheduleService.generate(anna, tournament.getId()))
                .isInstanceOf(InvalidTournamentException.class)
                .hasMessage("Choose at least one pitch for the tournament");
    }

    @Test
    void makesTheWholeBracketOfAKnockoutWithEightTeams() {
        Tournament tournament = readyTournament("Cup", "KNOCKOUT", false, KICKOFF, 8, pitchOne, pitchTwo);

        List<MatchView> matches = scheduleService.generate(anna, tournament.getId());

        assertThat(matches).hasSize(7);
        assertThat(matches).extracting(MatchView::round).containsExactly(1, 1, 1, 1, 2, 2, 3);
        assertThat(tournamentService.get(anna, tournament.getId()).getStatus()).isEqualTo(TournamentStatus.RUNNING);

        // The first round has all the teams, in the order 1 v 8, 4 v 5, 2 v 7 and 3 v 6.
        List<MatchView> firstRound = matches.stream().filter(match -> match.round() == 1).toList();
        assertThat(firstRound).extracting(MatchView::homeTeam).containsExactly("Team 1", "Team 4", "Team 2", "Team 3");
        assertThat(firstRound).extracting(MatchView::awayTeam).containsExactly("Team 8", "Team 5", "Team 7", "Team 6");

        // The later rounds do not know their teams yet.
        List<MatchView> laterRounds = matches.stream().filter(match -> match.round() > 1).toList();
        assertThat(laterRounds).allSatisfy(match -> {
            assertThat(match.homeTeam()).isNull();
            assertThat(match.awayTeam()).isNull();
        });
    }

    @Test
    void linksEveryMatchToTheMatchWhereItsWinnerGoes() {
        Tournament tournament = readyTournament("Cup", "KNOCKOUT", false, KICKOFF, 8, pitchOne, pitchTwo);

        List<MatchView> matches = scheduleService.generate(anna, tournament.getId());

        List<MatchView> firstRound = matches.stream().filter(match -> match.round() == 1).toList();
        List<MatchView> secondRound = matches.stream().filter(match -> match.round() == 2).toList();
        MatchView finalMatch = matches.get(matches.size() - 1);

        // The winners of the first two matches go to the same match, one as home and one as away.
        assertThat(firstRound.get(0).nextMatchId()).isEqualTo(secondRound.get(0).id());
        assertThat(firstRound.get(1).nextMatchId()).isEqualTo(secondRound.get(0).id());
        assertThat(firstRound.get(0).nextMatchSlot()).isEqualTo("HOME");
        assertThat(firstRound.get(1).nextMatchSlot()).isEqualTo("AWAY");
        assertThat(firstRound.get(2).nextMatchId()).isEqualTo(secondRound.get(1).id());
        assertThat(firstRound.get(3).nextMatchId()).isEqualTo(secondRound.get(1).id());

        // The two matches of the second round go to the final, and the final goes nowhere.
        assertThat(secondRound).allSatisfy(match -> assertThat(match.nextMatchId()).isEqualTo(finalMatch.id()));
        assertThat(finalMatch.nextMatchId()).isNull();
        assertThat(finalMatch.nextMatchSlot()).isNull();
    }

    @Test
    void givesTheByesToTheBestSeedsWithFiveTeams() {
        Tournament tournament = readyTournament("Cup", "KNOCKOUT", false, KICKOFF, 5, pitchOne, pitchTwo);

        List<MatchView> matches = scheduleService.generate(anna, tournament.getId());

        assertThat(matches).hasSize(4);
        assertThat(matches).extracting(MatchView::round).containsExactly(1, 2, 2, 3);
        MatchView firstRound = matches.get(0);
        assertThat(firstRound.homeTeam()).isEqualTo("Team 4");
        assertThat(firstRound.awayTeam()).isEqualTo("Team 5");

        List<MatchView> secondRound = matches.stream().filter(match -> match.round() == 2).toList();
        assertThat(secondRound).extracting(MatchView::homeTeam).containsExactlyInAnyOrder("Team 1", "Team 2");
        assertThat(secondRound).extracting(MatchView::awayTeam).containsExactlyInAnyOrder(null, "Team 3");
    }

    @Test
    void startsALaterRoundOnlyAfterTheRoundBeforeIt() {
        Tournament tournament = readyTournament("Cup", "KNOCKOUT", false, KICKOFF, 8, pitchOne, pitchTwo);

        List<MatchView> matches = scheduleService.generate(anna, tournament.getId());

        for (int round = 2; round <= 3; round++) {
            int thisRound = round;
            OffsetDateTime lastEndOfEarlier = matches.stream()
                    .filter(match -> match.round() == thisRound - 1)
                    .map(MatchView::endsAt)
                    .max(java.util.Comparator.naturalOrder()).orElseThrow();
            OffsetDateTime firstStart = matches.stream()
                    .filter(match -> match.round() == thisRound)
                    .map(MatchView::startsAt)
                    .min(java.util.Comparator.naturalOrder()).orElseThrow();
            assertThat(firstStart).isAfterOrEqualTo(lastEndOfEarlier);
        }
    }

    @Test
    void makesOnlyTheFinalForAKnockoutOfTwoTeams() {
        Tournament tournament = readyTournament("Cup", "KNOCKOUT", false, KICKOFF, 2, pitchOne);

        List<MatchView> matches = scheduleService.generate(anna, tournament.getId());

        assertThat(matches).hasSize(1);
        assertThat(matches.get(0).nextMatchId()).isNull();
        assertThat(matches.get(0).homeTeam()).isEqualTo("Team 1");
        assertThat(matches.get(0).awayTeam()).isEqualTo("Team 2");
    }

    @Test
    void refusesAKnockoutWithFewerThanTwoTeams() {
        Tournament tournament = readyTournament("Cup", "KNOCKOUT", false, KICKOFF, 1, pitchOne);

        assertThatThrownBy(() -> scheduleService.generate(anna, tournament.getId()))
                .isInstanceOf(InvalidTournamentException.class)
                .hasMessage("A knockout needs at least 2 teams");
    }

    @Test
    void makesTheScheduleOnlyOnce() {
        Tournament tournament = readyTournament("Winter Cup", "LEAGUE", false, KICKOFF, 4, pitchOne);
        scheduleService.generate(anna, tournament.getId());

        assertThatThrownBy(() -> scheduleService.generate(anna, tournament.getId()))
                .isInstanceOf(TournamentLockedException.class);
    }

    @Test
    void doesNotFindTheTournamentOfAnotherOrganizer() {
        Tournament tournament = readyTournament("Winter Cup", "LEAGUE", false, KICKOFF, 4, pitchOne);

        assertThatThrownBy(() -> scheduleService.generate(luca, tournament.getId()))
                .isInstanceOf(TournamentNotFoundException.class);
        assertThatThrownBy(() -> scheduleService.list(luca, tournament.getId()))
                .isInstanceOf(TournamentNotFoundException.class);
    }

    @Test
    void refusesToUseAPitchThatAnotherTournamentUsesAtTheSameTime() {
        Tournament first = readyTournament("Winter Cup", "LEAGUE", false, KICKOFF, 4, pitchOne);
        Tournament second = readyTournament("Spring Cup", "LEAGUE", false, KICKOFF, 4, pitchOne);
        scheduleService.generate(anna, first.getId());

        assertThatThrownBy(() -> scheduleService.generate(anna, second.getId()))
                .isInstanceOf(ScheduleConflictException.class);
        assertThat(tournamentService.get(anna, second.getId()).getStatus()).isEqualTo(TournamentStatus.DRAFT);
    }

    @Test
    void allowsTwoTournamentsOnTheSamePitchAtDifferentTimes() {
        Tournament first = readyTournament("Winter Cup", "LEAGUE", false, KICKOFF, 4, pitchOne);
        Tournament second = readyTournament("Spring Cup", "LEAGUE", false, KICKOFF.plusDays(30), 4, pitchOne);
        scheduleService.generate(anna, first.getId());

        assertThat(scheduleService.generate(anna, second.getId())).hasSize(6);
    }

    // The target for the response time says that a schedule for 64 teams (2,016 matches) takes under ten seconds.
    @Test
    void makesTheScheduleOf64TeamsInUnderTenSeconds() {
        Pitch pitchThree = pitchService.create(anna, "Pitch 3", "Campo Rigamonti");
        Pitch pitchFour = pitchService.create(anna, "Pitch 4", "Campo Rigamonti");
        Tournament tournament = readyTournament("Big Cup", "LEAGUE", false, KICKOFF, 64,
                pitchOne, pitchTwo, pitchThree, pitchFour);

        long start = System.nanoTime();
        List<MatchView> matches = scheduleService.generate(anna, tournament.getId());
        Duration time = Duration.ofNanos(System.nanoTime() - start);

        assertThat(matches).hasSize(2016);
        assertThat(time).isLessThan(Duration.ofSeconds(10));
    }

    // A tournament in the draft state, with the given number of teams and the given pitches.
    private Tournament readyTournament(String name, String format, boolean doubleRound, OffsetDateTime kickoff,
                                       int teamCount, Pitch... pitches) {
        Tournament tournament = tournamentService.create(anna,
                new TournamentRequest(name, format, doubleRound, kickoff, null, null));
        for (Pitch pitch : pitches) {
            tournamentService.choosePitch(anna, tournament.getId(), pitch.getId());
        }
        for (int i = 0; i < teamCount; i++) {
            teamCounter++;
            Team team = teamService.create(anna, "Team " + teamCounter, null);
            tournamentService.enterTeam(anna, tournament.getId(), team.getId(), null);
        }
        return tournament;
    }
}
