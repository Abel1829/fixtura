package com.fixtura.backend.publicapi;

import com.fixtura.backend.tournaments.Tournament;

import java.time.OffsetDateTime;

// A tournament as spectators see it. It does not show the organizer.
public record PublicTournament(Long id, String name, String format, String status, boolean doubleRound,
                               OffsetDateTime firstKickoff) {

    public static PublicTournament from(Tournament tournament) {
        return new PublicTournament(tournament.getId(), tournament.getName(), tournament.getFormat().name(),
                tournament.getStatus().name(), tournament.isDoubleRound(), tournament.getFirstKickoff());
    }
}
