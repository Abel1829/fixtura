package com.fixtura.backend.tournaments;

import java.time.OffsetDateTime;

// doubleRound, matchMinutes and breakMinutes are optional. The defaults are a single round,
// 90 minutes for a match and 15 minutes between two matches.
public record TournamentRequest(String name, String format, Boolean doubleRound,
                                OffsetDateTime firstKickoff, Integer matchMinutes, Integer breakMinutes) {
}
