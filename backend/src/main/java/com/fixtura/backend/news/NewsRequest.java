package com.fixtura.backend.news;

// The tournament is optional. A post without one is general news.
public record NewsRequest(String title, String body, Long tournamentId) {
}
