package com.fixtura.backend.news;

import java.time.OffsetDateTime;

public record NewsResponse(Long id, String title, String body, Long tournamentId,
                           OffsetDateTime createdAt, OffsetDateTime updatedAt) {

    public static NewsResponse from(NewsPost post) {
        return new NewsResponse(post.getId(), post.getTitle(), post.getBody(), post.getTournamentId(),
                post.getCreatedAt(), post.getUpdatedAt());
    }
}
