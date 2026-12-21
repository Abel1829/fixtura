package com.fixtura.backend.publicapi;

import java.time.OffsetDateTime;

// A match as spectators see it, with the score. It does not show the referee. In a knockout a team can be
// empty (null) until the winner of an earlier match is known.
public record PublicMatch(Long id, Long tournamentId, String tournamentName, int round,
                          OffsetDateTime startsAt, OffsetDateTime endsAt, String pitchName, String locationName,
                          Long homeEntryId, String homeTeam, Long awayEntryId, String awayTeam,
                          String status, int homeScore, int awayScore,
                          Integer homePenalties, Integer awayPenalties,
                          Long nextMatchId, String nextMatchSlot) {
}
