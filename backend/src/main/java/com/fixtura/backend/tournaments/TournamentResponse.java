package com.fixtura.backend.tournaments;

import java.time.OffsetDateTime;

public record TournamentResponse(Long id, String name, String format, boolean doubleRound,
                                 OffsetDateTime firstKickoff, int matchMinutes, int breakMinutes,
                                 String status) {

    public static TournamentResponse from(Tournament tournament) {
        return new TournamentResponse(
                tournament.getId(), tournament.getName(), tournament.getFormat().name(),
                tournament.isDoubleRound(), tournament.getFirstKickoff(), tournament.getMatchMinutes(),
                tournament.getBreakMinutes(), tournament.getStatus().name());
    }
}
