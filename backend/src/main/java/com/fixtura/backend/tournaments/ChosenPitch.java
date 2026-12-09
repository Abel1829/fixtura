package com.fixtura.backend.tournaments;

// A pitch of a tournament, with the name and the place that the organizer gave it.
public record ChosenPitch(Long pitchId, String name, String locationName) {
}
