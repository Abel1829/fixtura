package com.fixtura.backend.pitches;

public record PitchResponse(Long id, String name, String locationName) {

    public static PitchResponse from(Pitch pitch) {
        return new PitchResponse(pitch.getId(), pitch.getName(), pitch.getLocationName());
    }
}
