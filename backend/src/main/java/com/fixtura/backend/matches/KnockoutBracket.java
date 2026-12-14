package com.fixtura.backend.matches;

import java.util.ArrayList;
import java.util.List;

// Works out the bracket of a knockout: who plays whom in the first round, and where the winner of
// each match goes next. It only works with numbers: the teams are numbered 1, 2, 3 and so on, in the
// order of their seeds (1 is the best seed).
//
// The bracket always has room for a power of two (2, 4, 8, 16 and so on) of teams. If there are
// fewer teams, the empty places are byes. The best seeds are paired with the empty places, so
// they do not play in the first round, and they enter the bracket in the second round.
//
// The seeds are placed so that the best ones can only meet late: with 8 places the first round is
// 1 against 8, 4 against 5, 2 against 7 and 3 against 6, so seeds 1 and 2 can only meet in the final.
public final class KnockoutBracket {

    private KnockoutBracket() {
    }

    // One match of the bracket. The round starts at 1, and the position counts the places in the round
    // from 0. A seed is only given when the team is already known: in the first round, or when
    // the team has a bye. The other team is the winner of an earlier match.
    //
    // The winner goes to the match at (nextRound, nextPosition), as the home or as the away team.
    // The final has no next match.
    public record BracketMatch(int round, int position, Integer homeSeed, Integer awaySeed,
                               Integer nextRound, Integer nextPosition, boolean winnerGoesHome) {
    }

    public static List<BracketMatch> build(int teamCount) {
        if (teamCount < 2) {
            throw new IllegalArgumentException("A knockout needs at least 2 teams");
        }

        int size = 2;
        while (size < teamCount) {
            size *= 2;
        }
        int rounds = Integer.numberOfTrailingZeros(size);
        List<Integer> order = seedOrder(size);

        // What fills each place of the second round: a seed (a bye) or the winner of a first round match.
        // The winner of a first round match is shown as null.
        List<BracketMatch> matches = new ArrayList<>();
        Integer[] entering = new Integer[size / 2];
        for (int position = 0; position < size / 2; position++) {
            int first = order.get(2 * position);
            int second = order.get(2 * position + 1);
            boolean firstPlays = first <= teamCount;
            boolean secondPlays = second <= teamCount;

            if (firstPlays && secondPlays) {
                matches.add(match(1, position, first, second, rounds));
                entering[position] = null;
            } else {
                // One of the two is an empty place. The other one has a bye.
                entering[position] = firstPlays ? first : second;
            }
        }

        // The later rounds. Every match of these rounds exists, also when both places are byes.
        for (int round = 2; round <= rounds; round++) {
            int matchesInRound = size >> round;
            for (int position = 0; position < matchesInRound; position++) {
                Integer home = null;
                Integer away = null;
                if (round == 2) {
                    home = entering[2 * position];
                    away = entering[2 * position + 1];
                }
                matches.add(match(round, position, home, away, rounds));
            }
        }
        return matches;
    }

    private static BracketMatch match(int round, int position, Integer homeSeed, Integer awaySeed, int rounds) {
        if (round == rounds) {
            return new BracketMatch(round, position, homeSeed, awaySeed, null, null, false);
        }
        return new BracketMatch(round, position, homeSeed, awaySeed, round + 1, position / 2, position % 2 == 0);
    }

    // The seeds in the order of the places of the first round: places 0 and 1 play each other, 2 and 3, and so on.
    // For 8 places: 1, 8, 4, 5, 2, 7, 3, 6.
    static List<Integer> seedOrder(int size) {
        List<Integer> order = new ArrayList<>(List.of(1));
        while (order.size() < size) {
            int sum = order.size() * 2 + 1;
            List<Integer> next = new ArrayList<>();
            for (int seed : order) {
                next.add(seed);
                next.add(sum - seed);
            }
            order = next;
        }
        return order;
    }
}
