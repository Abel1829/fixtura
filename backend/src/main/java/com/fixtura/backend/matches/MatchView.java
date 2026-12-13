package com.fixtura.backend.matches;

import java.time.OffsetDateTime;

// A match as the organizer sees it, with the names of the teams and the pitch.
public record MatchView(Long id, int round, OffsetDateTime startsAt, OffsetDateTime endsAt,
                        Long pitchId, String pitchName,
                        Long homeEntryId, String homeTeam, Long awayEntryId, String awayTeam,
                        String status, Long refereeId) {
}
