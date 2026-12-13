package com.fixtura.backend.matches;

import java.util.List;

// The score is never stored. It is always counted from the goals of the match.
// A goal counts for the team of the player who scored it. An own goal counts for the other team.
public final class ScoreCalculator {

    private ScoreCalculator() {
    }

    public record ScoringEvent(EventType type, Long teamId) {
    }

    public record Score(int home, int away) {
    }

    public static Score calculate(Long homeTeamId, Long awayTeamId, List<ScoringEvent> events) {
        int home = 0;
        int away = 0;
        for (ScoringEvent event : events) {
            Long scoringTeam;
            if (event.type() == EventType.GOAL) {
                scoringTeam = event.teamId();
            } else if (event.type() == EventType.OWN_GOAL) {
                scoringTeam = event.teamId().equals(homeTeamId) ? awayTeamId : homeTeamId;
            } else {
                continue;
            }

            if (scoringTeam.equals(homeTeamId)) {
                home++;
            } else if (scoringTeam.equals(awayTeamId)) {
                away++;
            }
        }
        return new Score(home, away);
    }
}
