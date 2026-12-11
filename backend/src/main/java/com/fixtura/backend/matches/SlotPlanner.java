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

    public static List<PlannedMatch> plan(List<LeagueScheduler.Round> rounds, int pitchCount,
                                          OffsetDateTime firstKickoff, int matchMinutes, int breakMinutes) {
        if (pitchCount < 1) {
            throw new IllegalArgumentException("At least one pitch is needed");
        }

        List<PlannedMatch> planned = new ArrayList<>();
        int firstSlotOfRound = 0;
        for (LeagueScheduler.Round round : rounds) {
            List<LeagueScheduler.Pairing> pairings = round.pairings();
            for (int index = 0; index < pairings.size(); index++) {
                LeagueScheduler.Pairing pairing = pairings.get(index);
                int slot = firstSlotOfRound + index / pitchCount;
                int pitchIndex = index % pitchCount;

                OffsetDateTime start = firstKickoff.plusMinutes((long) slot * (matchMinutes + breakMinutes));
                planned.add(new PlannedMatch(round.number(), pairing.home(), pairing.away(),
                        pitchIndex, start, start.plusMinutes(matchMinutes)));
            }
            int slotsUsed = (pairings.size() + pitchCount - 1) / pitchCount;
            firstSlotOfRound += slotsUsed;
        }
        return planned;
    }
}
