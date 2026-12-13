package com.fixtura.backend.matches;

import com.fixtura.backend.matches.ScoreCalculator.Score;
import com.fixtura.backend.matches.ScoreCalculator.ScoringEvent;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

// These tests do not start Spring. They only test how the score is counted from the goals.
class ScoreCalculatorTest {

    private static final Long HOME = 1L;
    private static final Long AWAY = 2L;

    @Test
    void startsAtNilNil() {
        assertThat(ScoreCalculator.calculate(HOME, AWAY, List.of())).isEqualTo(new Score(0, 0));
    }

    @Test
    void countsAGoalForTheTeamOfThePlayerWhoScored() {
        assertThat(ScoreCalculator.calculate(HOME, AWAY, List.of(new ScoringEvent(EventType.GOAL, HOME))))
                .isEqualTo(new Score(1, 0));
        assertThat(ScoreCalculator.calculate(HOME, AWAY, List.of(new ScoringEvent(EventType.GOAL, AWAY))))
                .isEqualTo(new Score(0, 1));
    }

    @Test
    void countsAnOwnGoalForTheOtherTeam() {
        assertThat(ScoreCalculator.calculate(HOME, AWAY, List.of(new ScoringEvent(EventType.OWN_GOAL, HOME))))
                .isEqualTo(new Score(0, 1));
        assertThat(ScoreCalculator.calculate(HOME, AWAY, List.of(new ScoringEvent(EventType.OWN_GOAL, AWAY))))
                .isEqualTo(new Score(1, 0));
    }

    @Test
    void doesNotCountCardsAndSubstitutions() {
        List<ScoringEvent> events = List.of(
                new ScoringEvent(EventType.YELLOW_CARD, HOME),
                new ScoringEvent(EventType.RED_CARD, AWAY),
                new ScoringEvent(EventType.SUBSTITUTION, HOME));

        assertThat(ScoreCalculator.calculate(HOME, AWAY, events)).isEqualTo(new Score(0, 0));
    }

    @Test
    void addsUpGoalsAndOwnGoals() {
        List<ScoringEvent> events = List.of(
                new ScoringEvent(EventType.GOAL, HOME),
                new ScoringEvent(EventType.GOAL, HOME),
                new ScoringEvent(EventType.GOAL, AWAY),
                new ScoringEvent(EventType.OWN_GOAL, HOME));

        assertThat(ScoreCalculator.calculate(HOME, AWAY, events)).isEqualTo(new Score(2, 2));
    }
}
