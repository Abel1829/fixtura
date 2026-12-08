package com.fixtura.backend.teams;

public record PlayerResponse(Long id, Long teamId, String fullName, int shirtNumber) {

    public static PlayerResponse from(Player player) {
        return new PlayerResponse(player.getId(), player.getTeamId(), player.getFullName(), player.getShirtNumber());
    }
}
