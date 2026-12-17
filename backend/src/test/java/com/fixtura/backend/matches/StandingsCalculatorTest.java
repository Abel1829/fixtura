package com.fixtura.backend.matches;

import com.fixtura.backend.matches.StandingsCalculator.MatchResult;
import com.fixtura.backend.matches.StandingsCalculator.StandingRow;
import com.fixtura.backend.matches.StandingsCalculator.TeamEntry;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// These tests do not start Spring. They only test how the table is counted.
class StandingsCalculatorTest {

    private static TeamEntry team(long id, String name) {
        return new TeamEntry(id, id + 100, name);
    }

    @Test
    void countsPointsGoalsAndPositionsFromTheResults() {
        List<TeamEntry> teams = List.of(team(1, "Team B"), team(2, "Team A"), team(3, "Team C"));
        // A beats B 2-0, B and C draw 1-1, A and C draw 0-0
        List<MatchResult> results = List.of(
                new MatchResult(2L, 1L, 2, 0), new MatchResult(1L, 3L, 1, 1), new MatchResult(2L, 3L, 0, 0));

        List<StandingRow> table = StandingsCalculator.calculate(teams, results);

        assertThat(table).extracting(StandingRow::teamName).containsExactly("Team A", "Team C", "Team B");
        assertThat(table).extracting(StandingRow::position).containsExactly(1, 2, 3);
        assertThat(table).extracting(StandingRow::points).containsExactly(4, 2, 1);
        StandingRow first = table.get(0);
        assertThat(first.played()).isEqualTo(2);
        assertThat(first.won()).isEqualTo(1);
        assertThat(first.drawn()).isEqualTo(1);
        assertThat(first.lost()).isEqualTo(0);
        assertThat(first.goalsFor()).isEqualTo(2);
        assertThat(first.goalsAgainst()).isEqualTo(0);
        assertThat(first.goalDifference()).isEqualTo(2);
        assertThat(table.get(2).goalDifference()).isEqualTo(-2);
    }

    @Test
    void showsEveryTeamOnZeroBeforeAnyMatchIsFinishedSortedByName() {
        List<StandingRow> table = StandingsCalculator.calculate(
                List.of(team(1, "beta"), team(2, "Alpha"), team(3, "Gamma")), List.of());

        assertThat(table).extracting(StandingRow::teamName).containsExactly("Alpha", "beta", "Gamma");
        assertThat(table).allSatisfy(row -> {
            assertThat(row.points()).isZero();
            assertThat(row.played()).isZero();
        });
    }

    @Test
    void ranksByPointsBeforeGoalDifference() {
        // P draws 0-0 and wins 4-0. Q wins 1-0 twice. Q has more points but a smaller goal difference.
        List<StandingRow> table = StandingsCalculator.calculate(
                List.of(team(1, "P"), team(2, "Q"), team(3, "R"), team(4, "S")),
                List.of(new MatchResult(1L, 3L, 4, 0), new MatchResult(1L, 4L, 0, 0),
                        new MatchResult(2L, 3L, 1, 0), new MatchResult(2L, 4L, 1, 0)));

        assertThat(table.get(0).teamName()).isEqualTo("Q");
        assertThat(table.get(0).points()).isEqualTo(6);
        assertThat(table.get(1).teamName()).isEqualTo("P");
        assertThat(table.get(1).points()).isEqualTo(4);
    }

    @Test
    void ranksByGoalDifferenceBeforeGoalsScored() {
        // P wins 5-4 (difference +1, five goals). Q wins 2-0 (difference +2, two goals).
        List<StandingRow> table = StandingsCalculator.calculate(
                List.of(team(1, "P"), team(2, "Q"), team(3, "R"), team(4, "S")),
                List.of(new MatchResult(1L, 3L, 5, 4), new MatchResult(2L, 4L, 2, 0)));

        assertThat(table).extracting(StandingRow::teamName).startsWith("Q", "P");
    }

    @Test
    void ranksByGoalsScoredBeforeTheName() {
        // X and Y have 3 points and +1 goal difference, but Y scored more goals.
        List<StandingRow> table = StandingsCalculator.calculate(
                List.of(team(1, "X"), team(2, "Y"), team(3, "W"), team(4, "V")),
                List.of(new MatchResult(1L, 3L, 1, 0), new MatchResult(2L, 4L, 3, 2)));

        assertThat(table).extracting(StandingRow::teamName).containsExactly("Y", "X", "V", "W");
    }

    @Test
    void usesTheNameWhenTwoTeamsAreEqualInEverything() {
        List<StandingRow> table = StandingsCalculator.calculate(
                List.of(team(1, "beta"), team(2, "Alpha")), List.of(new MatchResult(1L, 2L, 1, 1)));

        assertThat(table).extracting(StandingRow::teamName).containsExactly("Alpha", "beta");
    }

    @Test
    void refusesAResultOfATeamThatIsNotInTheTournament() {
        assertThatThrownBy(() -> StandingsCalculator.calculate(
                List.of(team(1, "A")), List.of(new MatchResult(1L, 9L, 1, 0))))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
