package com.fixtura.backend.matches;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// These tests do not start Spring. They only test who wins a knockout match.
class KnockoutWinnerTest {

    @Test
    void givesTheWinToTheTeamWithMoreGoals() {
        assertThat(KnockoutWinner.winner(2, 0, null, null)).isEqualTo(MatchSide.HOME);
        assertThat(KnockoutWinner.winner(0, 3, null, null)).isEqualTo(MatchSide.AWAY);
    }

    @Test
    void doesNotLookAtThePenaltiesWhenTheGoalsAreNotLevel() {
        assertThat(KnockoutWinner.winner(1, 0, 0, 5)).isEqualTo(MatchSide.HOME);
    }

    @Test
    void letsThePenaltiesDecideWhenTheGoalsAreLevel() {
        assertThat(KnockoutWinner.winner(1, 1, 4, 3)).isEqualTo(MatchSide.HOME);
        assertThat(KnockoutWinner.winner(0, 0, 2, 4)).isEqualTo(MatchSide.AWAY);
    }

    @Test
    void refusesALevelMatchWithoutAPenaltyShootOutOrWithoutAWinner() {
        assertThatThrownBy(() -> KnockoutWinner.winner(1, 1, null, null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> KnockoutWinner.winner(1, 1, 3, null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> KnockoutWinner.winner(2, 2, 4, 4)).isInstanceOf(IllegalArgumentException.class);
    }
}
