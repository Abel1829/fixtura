package com.fixtura.backend.publicapi;

import java.time.OffsetDateTime;

// A news post as spectators see it. It does not show the organizer. The tournament is only given when
// spectators can see that tournament, so a post about a draft does not give its name away.
public record PublicNews(Long id, String title, String body, OffsetDateTime publishedAt,
                         Long tournamentId, String tournamentName) {
}
