package com.fixtura.backend.matches;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

// Puts the matches of a schedule in time and on pitches.
//
// Time is divided into slots. A slot lasts as long as a match plus the break. In each slot, every
// pitch can host one match. A round starts in a new slot, and its matches fill the pitches one
// after another, and then the next slot. In one round every team plays only once, so two matches
// of the same team can never be in the same slot. Two matches on the same pitch are always
// in different slots, so they do not overlap.
public final class SlotPlanner {

    private SlotPlanner() {
    }

    // The pitch is given by its place in the list of the pitches of the tournament.
    public record PlannedMatch(int round, int home, int away, int pitchIndex,
                               OffsetDateTime startsAt, OffsetDateTime endsAt) {
    }

    // One place in the timetable: a round, the number of the match in the round, a pitch and a time.
    public record Slot(int round, int indexInRound, int pitchIndex, OffsetDateTime startsAt, OffsetDateTime endsAt) {
    }

    // Gives a place in the timetable to every match, when the number of matches of each round is known.
    // This is used by the league and by the knockout.
    public static List<Slot> slots(List<Integer> matchesPerRound, int pitchCount,
                                   OffsetDateTime firstKickoff, int matchMinutes, int breakMinutes) {
        if (pitchCount < 1) {
            throw new IllegalArgumentException("At least one pitch is needed");
        }

        List<Slot> slots = new ArrayList<>();
        int firstSlotOfRound = 0;
        for (int round = 1; round <= matchesPerRound.size(); round++) {
            int matchCount = matchesPerRound.get(round - 1);
            for (int index = 0; index < matchCount; index++) {
                int slot = firstSlotOfRound + index / pitchCount;
                int pitchIndex = index % pitchCount;

                OffsetDateTime start = firstKickoff.plusMinutes((long) slot * (matchMinutes + breakMinutes));
                slots.add(new Slot(round, index, pitchIndex, start, start.plusMinutes(matchMinutes)));
            }
            int slotsUsed = (matchCount + pitchCount - 1) / pitchCount;
            firstSlotOfRound += slotsUsed;
        }
        return slots;
    }

    public static List<PlannedMatch> plan(List<LeagueScheduler.Round> rounds, int pitchCount,
                                          OffsetDateTime firstKickoff, int matchMinutes, int breakMinutes) {
        List<Integer> matchesPerRound = rounds.stream().map(round -> round.pairings().size()).toList();
        List<Slot> slots = slots(matchesPerRound, pitchCount, firstKickoff, matchMinutes, breakMinutes);

        List<PlannedMatch> planned = new ArrayList<>();
        for (Slot slot : slots) {
            LeagueScheduler.Pairing pairing = rounds.get(slot.round() - 1).pairings().get(slot.indexInRound());
            planned.add(new PlannedMatch(slot.round(), pairing.home(), pairing.away(),
                    slot.pitchIndex(), slot.startsAt(), slot.endsAt()));
        }
        return planned;
    }
}
