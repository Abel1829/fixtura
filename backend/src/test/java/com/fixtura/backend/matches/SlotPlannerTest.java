package com.fixtura.backend.matches;

import com.fixtura.backend.matches.SlotPlanner.PlannedMatch;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SlotPlannerTest {

    private static final OffsetDateTime KICKOFF = OffsetDateTime.parse("2027-01-02T10:00:00+01:00");

    @Test
    void putsTwoMatchesInEverySlotWhenThereAreTwoPitches() {
        List<PlannedMatch> planned = SlotPlanner.plan(LeagueScheduler.schedule(4, false), 2, KICKOFF, 90, 15);

        assertThat(planned).extracting(match -> match.startsAt().toLocalTime().toString())
                .containsExactly("10:00", "10:00", "11:45", "11:45", "13:30", "13:30");
        assertThat(planned).extracting(PlannedMatch::pitchIndex).containsExactly(0, 1, 0, 1, 0, 1);
        assertThat(planned).extracting(PlannedMatch::round).containsExactly(1, 1, 2, 2, 3, 3);
    }

    @Test
    void putsTheMatchesOneAfterAnotherWhenThereIsOnePitch() {
        List<PlannedMatch> planned = SlotPlanner.plan(LeagueScheduler.schedule(4, false), 1, KICKOFF, 90, 15);

        assertThat(planned).extracting(match -> match.startsAt().toLocalTime().toString())
                .containsExactly("10:00", "11:45", "13:30", "15:15", "17:00", "18:45");
        assertThat(planned).allSatisfy(match ->
                assertThat(match.endsAt()).isEqualTo(match.startsAt().plusMinutes(90)));
    }

    @Test
    void startsTheFirstMatchAtTheFirstKickoffAndKeepsTheRoundsInOrder() {
        List<PlannedMatch> planned = SlotPlanner.plan(LeagueScheduler.schedule(5, false), 2, KICKOFF, 90, 15);

        assertThat(planned).hasSize(10);
        assertThat(planned.get(0).startsAt()).isEqualTo(KICKOFF);
        // five rounds of two matches on two pitches make five slots of 105 minutes
        assertThat(planned.get(9).startsAt()).isEqualTo(KICKOFF.plusMinutes(4 * 105));
    }

    @Test
    void neverPutsTwoMatchesOnOnePitchOrOneTeamInTheSameTimeTogether() {
        for (int teams = 2; teams <= 12; teams++) {
            for (int pitches = 1; pitches <= 4; pitches++) {
                List<PlannedMatch> planned = SlotPlanner.plan(LeagueScheduler.schedule(teams, true), pitches, KICKOFF, 90, 15);
                for (int i = 0; i < planned.size(); i++) {
                    for (int j = i + 1; j < planned.size(); j++) {
                        PlannedMatch first = planned.get(i);
                        PlannedMatch second = planned.get(j);
                        boolean overlap = first.startsAt().isBefore(second.endsAt())
                                && second.startsAt().isBefore(first.endsAt());
                        if (!overlap) {
                            continue;
                        }
                        assertThat(first.pitchIndex()).isNotEqualTo(second.pitchIndex());
                        Set<Integer> teamsOfFirst = new HashSet<>(List.of(first.home(), first.away()));
                        assertThat(teamsOfFirst).doesNotContain(second.home(), second.away());
                    }
                }
            }
        }
    }

    @Test
    void refusesToPlanWithoutAPitch() {
        assertThatThrownBy(() -> SlotPlanner.plan(LeagueScheduler.schedule(4, false), 0, KICKOFF, 90, 15))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void givesEachMatchOfEachRoundASlotWhenOnlyTheNumberOfMatchesIsKnown() {
        // a knockout of 5 teams: one match in the first round, two in the second, one in the final
        List<SlotPlanner.Slot> slots = SlotPlanner.slots(List.of(1, 2, 1), 2, KICKOFF, 90, 15);

        assertThat(slots).extracting(SlotPlanner.Slot::round).containsExactly(1, 2, 2, 3);
        assertThat(slots).extracting(SlotPlanner.Slot::indexInRound).containsExactly(0, 0, 1, 0);
        assertThat(slots).extracting(slot -> slot.startsAt().toLocalTime().toString())
                .containsExactly("10:00", "11:45", "11:45", "13:30");
        assertThat(slots).extracting(SlotPlanner.Slot::pitchIndex).containsExactly(0, 0, 1, 0);
    }
}
