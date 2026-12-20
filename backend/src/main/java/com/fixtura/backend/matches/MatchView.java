package com.fixtura.backend.matches;

import java.time.OffsetDateTime;

// A match as the organizer sees it, with the names of the teams and the pitch.
// In a knockout, a team can be empty (null) until the winner of an earlier match is known.
public record MatchView(Long id, int round, OffsetDateTime startsAt, OffsetDateTime endsAt,
                        Long pitchId, String pitchName,
                        Long homeEntryId, String homeTeam, Long awayEntryId, String awayTeam,
                        String status, Long refereeId, Long nextMatchId, String nextMatchSlot,
                        Integer homePenalties, Integer awayPenalties) {
}
