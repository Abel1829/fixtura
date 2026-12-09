package com.fixtura.backend.tournaments;

public record EnteredTeam(Long entryId, Long teamId, String teamName, int seed) {
}
