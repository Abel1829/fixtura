package com.fixtura.backend.matches;

import com.fixtura.backend.matches.LeagueScheduler.Pairing;
import com.fixtura.backend.matches.LeagueScheduler.Round;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// These tests do not start Spring. They only test the circle method, so they run in a moment.
class LeagueSchedulerTest {

    @Test
    void givesFourTeamsThreeRoundsWithTheExpectedMatches() {
        List<Round> rounds = LeagueScheduler.schedule(4, false);

        assertThat(rounds).hasSize(3);
        assertThat(rounds.get(0).pairings()).containsExactly(new Pairing(0, 3), new Pairing(2, 1));
        assertThat(rounds.get(1).pairings()).containsExactly(new Pairing(2, 0), new Pairing(1, 3));
        assertThat(rounds.get(2).pairings()).containsExactly(new Pairing(0, 1), new Pairing(3, 2));
    }

    @Test
    void makesEveryPairOfTeamsMeetExactlyOnceInASingleRound() {
        for (int teams = 2; teams <= 20; teams++) {
            Set<String> pairs = new HashSet<>();
            for (Round round : LeagueScheduler.schedule(teams, false)) {
                for (Pairing pairing : round.pairings()) {
                    String pair = Math.min(pairing.home(), pairing.away()) + "-" + Math.max(pairing.home(), pairing.away());
                    assertThat(pairs.add(pair)).as("the pair %s meets twice with %s teams", pair, teams).isTrue();
                }
            }
            assertThat(pairs).hasSize(teams * (teams - 1) / 2);
        }
    }

    @Test
    void neverLetsATeamPlayTwiceInTheSameRound() {
        for (int teams = 2; teams <= 20; teams++) {
            for (Round round : LeagueScheduler.schedule(teams, true)) {
                Set<Integer> playing = new HashSet<>();
                for (Pairing pairing : round.pairings()) {
                    assertThat(playing.add(pairing.home())).isTrue();
                    assertThat(playing.add(pairing.away())).isTrue();
                }
            }
        }
    }

    @Test
    void letsOneTeamRestInEveryRoundWhenTheNumberOfTeamsIsOdd() {
        List<Round> rounds = LeagueScheduler.schedule(5, false);

        assertThat(rounds).hasSize(5);
        assertThat(rounds).allSatisfy(round -> assertThat(round.pairings()).hasSize(2));

        Map<Integer, Integer> matchesPerTeam = new HashMap<>();
        rounds.forEach(round -> round.pairings().forEach(pairing -> {
            matchesPerTeam.merge(pairing.home(), 1, Integer::sum);
            matchesPerTeam.merge(pairing.away(), 1, Integer::sum);
        }));
        assertThat(matchesPerTeam.values()).containsOnly(4);
    }

    @Test
    void playsEveryMatchTwiceWithHomeAndAwaySwappedInADoubleRound() {
        List<Round> rounds = LeagueScheduler.schedule(6, true);

        assertThat(rounds).hasSize(10);
        Map<String, Integer> directions = new HashMap<>();
        Map<Integer, Integer> homeMinusAway = new HashMap<>();
        for (Round round : rounds) {
            for (Pairing pairing : round.pairings()) {
                directions.merge(pairing.home() + ">" + pairing.away(), 1, Integer::sum);
                homeMinusAway.merge(pairing.home(), 1, Integer::sum);
                homeMinusAway.merge(pairing.away(), -1, Integer::sum);
            }
        }
        assertThat(directions).hasSize(30);
        assertThat(directions.values()).containsOnly(1);
        assertThat(homeMinusAway.values()).containsOnly(0);
    }

    @Test
    void keepsTheDifferenceBetweenHomeAndAwayMatchesSmallInASingleRound() {
        for (int teams = 2; teams <= 30; teams++) {
            Map<Integer, Integer> homeMinusAway = new HashMap<>();
            for (Round round : LeagueScheduler.schedule(teams, false)) {
                for (Pairing pairing : round.pairings()) {
                    homeMinusAway.merge(pairing.home(), 1, Integer::sum);
                    homeMinusAway.merge(pairing.away(), -1, Integer::sum);
                }
            }
            // A variable that changes in the loop cannot be used inside a lambda, so the check is a plain loop.
            for (int difference : homeMinusAway.values()) {
                assertThat(Math.abs(difference)).as("%s teams", teams).isLessThanOrEqualTo(2);
            }
        }
    }

    @Test
    void refusesALeagueWithFewerThanTwoTeams() {
        assertThatThrownBy(() -> LeagueScheduler.schedule(1, false)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> LeagueScheduler.schedule(0, false)).isInstanceOf(IllegalArgumentException.class);
    }
}
