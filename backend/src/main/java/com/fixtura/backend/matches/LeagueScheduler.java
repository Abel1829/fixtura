package com.fixtura.backend.matches;

import java.util.ArrayList;
import java.util.List;

// Works out who plays whom in a league, with the circle method.
//
// The teams are numbered 0, 1, 2 and so on, in the order of their seeds. The first team stays in
// its place and all the others move one place round the circle after every round. In each round,
// the team at the top of the list plays the team at the bottom, the second plays the second from
// the bottom, and so on. This gives every team exactly one match in every round, and every pair
// of teams meets exactly once.
//
// With an odd number of teams, an extra empty place (a bye) is added. The team that meets
// the empty place rests in that round.
public final class LeagueScheduler {

    private static final int BYE = -1;

    private LeagueScheduler() {
    }

    // A match between two teams, given by their numbers. The first one plays at home.
    public record Pairing(int home, int away) {
    }

    public record Round(int number, List<Pairing> pairings) {
    }

    public static List<Round> schedule(int teamCount, boolean doubleRound) {
        if (teamCount < 2) {
            throw new IllegalArgumentException("A league needs at least 2 teams");
        }
        List<Round> firstHalf = singleRound(teamCount);
        if (!doubleRound) {
            return firstHalf;
        }

        // In a double round, the second half has the same matches with home and away swapped.
        List<Round> all = new ArrayList<>(firstHalf);
        int offset = firstHalf.size();
        for (Round round : firstHalf) {
            List<Pairing> swapped = round.pairings().stream()
                    .map(pairing -> new Pairing(pairing.away(), pairing.home()))
                    .toList();
            all.add(new Round(offset + round.number(), swapped));
        }
        return all;
    }

    private static List<Round> singleRound(int teamCount) {
        List<Integer> teams = new ArrayList<>();
        for (int team = 0; team < teamCount; team++) {
            teams.add(team);
        }
        if (teamCount % 2 == 1) {
            teams.add(BYE);
        }

        int size = teams.size();
        List<Round> rounds = new ArrayList<>();
        for (int round = 0; round < size - 1; round++) {
            List<Pairing> pairings = new ArrayList<>();
            for (int place = 0; place < size / 2; place++) {
                int top = teams.get(place);
                int bottom = teams.get(size - 1 - place);
                if (top == BYE || bottom == BYE) {
                    continue;
                }
                // Home and away change from place to place and from round to round, so that no team
                // plays much more at home than away.
                boolean topPlaysAtHome = place == 0 ? round % 2 == 0 : place % 2 == 0;
                pairings.add(topPlaysAtHome ? new Pairing(top, bottom) : new Pairing(bottom, top));
            }
            rounds.add(new Round(round + 1, pairings));

            // The first team stays, and the last team moves to the second place.
            teams.add(1, teams.remove(size - 1));
        }
        return rounds;
    }
}
