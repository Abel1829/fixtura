package com.fixtura.backend.publicapi;

// The names of the rounds of a knockout, as spectators know them.
public final class RoundNames {

    private RoundNames() {
    }

    // The round starts at 1. The bracket has room for 2 to the power of the number of rounds teams,
    // and every round halves the number of teams that are left.
    public static String name(int round, int totalRounds) {
        int teamsLeft = 1 << (totalRounds - round + 1);
        return switch (teamsLeft) {
            case 2 -> "Final";
            case 4 -> "Semi-finals";
            case 8 -> "Quarter-finals";
            default -> "Round of " + teamsLeft;
        };
    }
}
