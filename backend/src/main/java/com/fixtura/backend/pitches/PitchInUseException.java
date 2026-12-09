package com.fixtura.backend.pitches;

import com.fixtura.backend.common.ConflictException;

public class PitchInUseException extends ConflictException {

    public PitchInUseException() {
        super("The pitch is chosen for a tournament, so it cannot be deleted");
    }
}
