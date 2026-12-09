package com.fixtura.backend.tournaments;

// The seed is optional. Without it, the team gets the next free number.
public record EntryRequest(Long teamId, Integer seed) {
}
