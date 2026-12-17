package com.fixtura.backend.matches;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// Counts the league table from the finished matches. It is never stored or typed in.
//
// A win gives 3 points, a draw 1 point and a defeat 0 points. The teams are ranked by points, then by
// goal difference, then by goals scored, and at last by name, so that the order is always the same.
public final class StandingsCalculator {

    static final int POINTS_FOR_A_WIN = 3;
    static final int POINTS_FOR_A_DRAW = 1;

    private StandingsCalculator() {
    }

    // A team of the tournament. The entry is the registration of the team in the tournament.
    public record TeamEntry(Long entryId, Long teamId, String name) {
    }

    // The result of one finished match, as the goals of each team.
    public record MatchResult(Long homeEntryId, Long awayEntryId, int homeGoals, int awayGoals) {
    }

    public record StandingRow(int position, Long entryId, Long teamId, String teamName,
                              int played, int won, int drawn, int lost,
                              int goalsFor, int goalsAgainst, int goalDifference, int points) {
    }

    private static final class Totals {
        int played;
        int won;
        int drawn;
        int lost;
        int goalsFor;
        int goalsAgainst;

        void add(int scored, int conceded) {
            played++;
            goalsFor += scored;
            goalsAgainst += conceded;
            if (scored > conceded) {
                won++;
            } else if (scored == conceded) {
                drawn++;
            } else {
                lost++;
            }
        }

        int points() {
            return won * POINTS_FOR_A_WIN + drawn * POINTS_FOR_A_DRAW;
        }

        int goalDifference() {
            return goalsFor - goalsAgainst;
        }
    }

    public static List<StandingRow> calculate(List<TeamEntry> teams, List<MatchResult> results) {
        Map<Long, Totals> totals = new LinkedHashMap<>();
        for (TeamEntry team : teams) {
            totals.put(team.entryId(), new Totals());
        }

        for (MatchResult result : results) {
            Totals home = totals.get(result.homeEntryId());
            Totals away = totals.get(result.awayEntryId());
            if (home == null || away == null) {
                throw new IllegalArgumentException("A match has a team that is not in the tournament");
            }
            home.add(result.homeGoals(), result.awayGoals());
            away.add(result.awayGoals(), result.homeGoals());
        }

        Comparator<TeamEntry> ranking = Comparator
                .comparingInt((TeamEntry team) -> totals.get(team.entryId()).points()).reversed()
                .thenComparing(Comparator.comparingInt((TeamEntry team) -> totals.get(team.entryId()).goalDifference()).reversed())
                .thenComparing(Comparator.comparingInt((TeamEntry team) -> totals.get(team.entryId()).goalsFor).reversed())
                .thenComparing(TeamEntry::name, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(TeamEntry::entryId);

        List<TeamEntry> sorted = teams.stream().sorted(ranking).toList();
        List<StandingRow> rows = new ArrayList<>();
        for (int index = 0; index < sorted.size(); index++) {
            TeamEntry team = sorted.get(index);
            Totals t = totals.get(team.entryId());
            rows.add(new StandingRow(index + 1, team.entryId(), team.teamId(), team.name(),
                    t.played, t.won, t.drawn, t.lost, t.goalsFor, t.goalsAgainst, t.goalDifference(), t.points()));
        }
        return rows;
    }
}
