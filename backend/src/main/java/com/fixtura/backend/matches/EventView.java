package com.fixtura.backend.matches;

public record EventView(Long id, String type, int minute, int addedMinute, Long teamId,
                        Long playerId, String playerName, Long otherPlayerId, String otherPlayerName) {
}
