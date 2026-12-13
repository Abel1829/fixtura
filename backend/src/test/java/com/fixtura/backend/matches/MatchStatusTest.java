package com.fixtura.backend.matches;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MatchStatusTest {

    @Test
    void goesThroughTheFiveStatusesInOrder() {
        assertThat(MatchStatus.SCHEDULED.next()).isEqualTo(MatchStatus.FIRST_HALF);
        assertThat(MatchStatus.FIRST_HALF.next()).isEqualTo(MatchStatus.HALF_TIME);
        assertThat(MatchStatus.HALF_TIME.next()).isEqualTo(MatchStatus.SECOND_HALF);
        assertThat(MatchStatus.SECOND_HALF.next()).isEqualTo(MatchStatus.FINISHED);
    }

    @Test
    void hasNothingAfterTheEnd() {
        assertThatThrownBy(MatchStatus.FINISHED::next).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void isInPlayOnlyInTheTwoHalves() {
        assertThat(MatchStatus.SCHEDULED.isInPlay()).isFalse();
        assertThat(MatchStatus.FIRST_HALF.isInPlay()).isTrue();
        assertThat(MatchStatus.HALF_TIME.isInPlay()).isFalse();
        assertThat(MatchStatus.SECOND_HALF.isInPlay()).isTrue();
        assertThat(MatchStatus.FINISHED.isInPlay()).isFalse();
    }
}
