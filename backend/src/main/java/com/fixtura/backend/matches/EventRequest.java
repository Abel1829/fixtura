package com.fixtura.backend.matches;

// The type is GOAL, OWN_GOAL, YELLOW_CARD, RED_CARD or SUBSTITUTION. For a substitution, playerId is the
// player who goes off and otherPlayerId is the player who comes on. The added minutes are optional.
public record EventRequest(String type, Long playerId, Long otherPlayerId, Integer minute, Integer addedMinute) {
}
