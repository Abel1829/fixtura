package com.fixtura.backend.matches;

// The result of a penalty shoot-out, as the number of penalties that each team scored.
public record PenaltiesRequest(Integer homePenalties, Integer awayPenalties) {
}
