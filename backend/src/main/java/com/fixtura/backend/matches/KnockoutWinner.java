package com.fixtura.backend.matches;

// Decides who wins a knockout match. There is no draw: if the goals are level, the penalty shoot-out decides.
public final class KnockoutWinner {

    private KnockoutWinner() {
    }

    public static MatchSide winner(int homeGoals, int awayGoals, Integer homePenalties, Integer awayPenalties) {
        if (homeGoals != awayGoals) {
            return homeGoals > awayGoals ? MatchSide.HOME : MatchSide.AWAY;
        }
        if (homePenalties == null || awayPenalties == null) {
            throw new IllegalArgumentException("A level match needs a penalty shoot-out");
        }
        if (homePenalties.equals(awayPenalties)) {
            throw new IllegalArgumentException("A penalty shoot-out has a winner");
        }
        return homePenalties > awayPenalties ? MatchSide.HOME : MatchSide.AWAY;
    }
}
