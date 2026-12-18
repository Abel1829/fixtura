package com.fixtura.backend.matches;

import com.fixtura.backend.matches.KnockoutBracket.BracketMatch;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// These tests do not start Spring. They only test the bracket of a knockout.
class KnockoutBracketTest {

    @Test
    void placesTheSeedsSoThatTheBestCanOnlyMeetLate() {
        assertThat(KnockoutBracket.seedOrder(2)).containsExactly(1, 2);
        assertThat(KnockoutBracket.seedOrder(4)).containsExactly(1, 4, 2, 3);
        assertThat(KnockoutBracket.seedOrder(8)).containsExactly(1, 8, 4, 5, 2, 7, 3, 6);
    }

    @Test
    void makesOnlyTheFinalForTwoTeams() {
        List<BracketMatch> bracket = KnockoutBracket.build(2);

        assertThat(bracket).hasSize(1);
        BracketMatch finalMatch = bracket.get(0);
        assertThat(finalMatch.round()).isEqualTo(1);
        assertThat(finalMatch.homeSeed()).isEqualTo(1);
        assertThat(finalMatch.awaySeed()).isEqualTo(2);
        assertThat(finalMatch.nextRound()).isNull();
    }

    @Test
    void makesThePairsOfTheFirstRoundForEightTeams() {
        List<BracketMatch> firstRound = KnockoutBracket.build(8).stream()
                .filter(match -> match.round() == 1)
                .toList();

        assertThat(firstRound).extracting(BracketMatch::homeSeed).containsExactly(1, 4, 2, 3);
        assertThat(firstRound).extracting(BracketMatch::awaySeed).containsExactly(8, 5, 7, 6);
    }

    @Test
    void sendsTheWinnersOfTwoNeighbourMatchesToTheSameNextMatchOneAsHomeAndOneAsAway() {
        List<BracketMatch> bracket = KnockoutBracket.build(8);
        BracketMatch first = bracket.get(0);
        BracketMatch second = bracket.get(1);

        assertThat(first.nextRound()).isEqualTo(2);
        assertThat(first.nextPosition()).isEqualTo(0);
        assertThat(first.winnerGoesHome()).isTrue();
        assertThat(second.nextRound()).isEqualTo(2);
        assertThat(second.nextPosition()).isEqualTo(0);
        assertThat(second.winnerGoesHome()).isFalse();
    }

    @Test
    void givesTheByesToTheBestSeedsWithFiveTeams() {
        List<BracketMatch> bracket = KnockoutBracket.build(5);

        // Only 4 against 5 is played in the first round.
        List<BracketMatch> firstRound = bracket.stream().filter(match -> match.round() == 1).toList();
        assertThat(firstRound).hasSize(1);
        assertThat(firstRound.get(0).homeSeed()).isEqualTo(4);
        assertThat(firstRound.get(0).awaySeed()).isEqualTo(5);

        // Seeds 1, 2 and 3 come in at the second round. Seed 1 waits for the winner of 4 against 5.
        List<BracketMatch> secondRound = bracket.stream().filter(match -> match.round() == 2).toList();
        assertThat(secondRound).hasSize(2);
        assertThat(secondRound.get(0).homeSeed()).isEqualTo(1);
        assertThat(secondRound.get(0).awaySeed()).isNull();
        assertThat(secondRound.get(1).homeSeed()).isEqualTo(2);
        assertThat(secondRound.get(1).awaySeed()).isEqualTo(3);
    }

    @Test
    void makesTheLastMatchWithoutANextMatchAndWithoutKnownTeams() {
        List<BracketMatch> bracket = KnockoutBracket.build(8);
        BracketMatch finalMatch = bracket.get(bracket.size() - 1);

        assertThat(finalMatch.round()).isEqualTo(3);
        assertThat(finalMatch.nextRound()).isNull();
        assertThat(finalMatch.homeSeed()).isNull();
        assertThat(finalMatch.awaySeed()).isNull();
    }

    @Test
    void alwaysMakesOneMatchLessThanTheNumberOfTeams() {
        for (int teams = 2; teams <= 64; teams++) {
            assertThat(KnockoutBracket.build(teams)).as("%s teams", teams).hasSize(teams - 1);
        }
    }

    @Test
    void knowsEveryTeamExactlyOnceAtTheStart() {
        for (int teams = 2; teams <= 64; teams++) {
            Map<Integer, Integer> count = new HashMap<>();
            for (BracketMatch match : KnockoutBracket.build(teams)) {
                if (match.homeSeed() != null) {
                    count.merge(match.homeSeed(), 1, Integer::sum);
                }
                if (match.awaySeed() != null) {
                    count.merge(match.awaySeed(), 1, Integer::sum);
                }
            }
            assertThat(count).as("%s teams", teams).hasSize(teams);
            assertThat(count.values()).containsOnly(1);
        }
    }

    @Test
    void fillsEveryPlaceOfEveryMatchExactlyOnceWithAKnownSeedOrAWinner() {
        for (int teams = 2; teams <= 64; teams++) {
            List<BracketMatch> bracket = KnockoutBracket.build(teams);
            Map<String, Integer> fed = new HashMap<>();
            for (BracketMatch match : bracket) {
                if (match.nextRound() != null) {
                    String place = match.nextRound() + ":" + match.nextPosition() + ":" + (match.winnerGoesHome() ? "H" : "A");
                    fed.merge(place, 1, Integer::sum);
                }
            }
            for (BracketMatch match : bracket) {
                int home = (match.homeSeed() != null ? 1 : 0) + fed.getOrDefault(match.round() + ":" + match.position() + ":H", 0);
                int away = (match.awaySeed() != null ? 1 : 0) + fed.getOrDefault(match.round() + ":" + match.position() + ":A", 0);
                assertThat(home).as("home place of %s with %s teams", match, teams).isEqualTo(1);
                assertThat(away).as("away place of %s with %s teams", match, teams).isEqualTo(1);
            }
        }
    }

    @Test
    void letsTheBestSeedsSkipTheFirstRoundAndTheOthersPlayIt() {
        for (int teams = 2; teams <= 64; teams++) {
            int size = 2;
            while (size < teams) {
                size *= 2;
            }
            int byes = size - teams;

            Set<Integer> playFirstRound = new HashSet<>();
            for (BracketMatch match : KnockoutBracket.build(teams)) {
                if (match.round() == 1) {
                    playFirstRound.add(match.homeSeed());
                    playFirstRound.add(match.awaySeed());
                }
            }
            for (int seed = 1; seed <= teams; seed++) {
                assertThat(playFirstRound.contains(seed)).as("seed %s with %s teams", seed, teams).isEqualTo(seed > byes);
            }
        }
    }

    @Test
    void refusesFewerThanTwoTeams() {
        assertThatThrownBy(() -> KnockoutBracket.build(1)).isInstanceOf(IllegalArgumentException.class);
    }
}
