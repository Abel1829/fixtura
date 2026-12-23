package com.fixtura.backend.publicapi;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class RoundNamesTest {

    @Test
    void callsTheLastRoundTheFinal() {
        for (int rounds = 1; rounds <= 6; rounds++) {
            assertThat(RoundNames.name(rounds, rounds)).as("%s rounds", rounds).isEqualTo("Final");
        }
    }

    @Test
    void namesTheRoundsBeforeTheFinal() {
        assertThat(RoundNames.name(1, 2)).isEqualTo("Semi-finals");
        assertThat(RoundNames.name(1, 3)).isEqualTo("Quarter-finals");
        assertThat(RoundNames.name(2, 3)).isEqualTo("Semi-finals");
        assertThat(RoundNames.name(1, 4)).isEqualTo("Round of 16");
        assertThat(RoundNames.name(2, 4)).isEqualTo("Quarter-finals");
    }

    @Test
    void usesTheNumberOfTeamsForTheBiggerRounds() {
        assertThat(RoundNames.name(1, 5)).isEqualTo("Round of 32");
        assertThat(RoundNames.name(1, 6)).isEqualTo("Round of 64");
    }
}
