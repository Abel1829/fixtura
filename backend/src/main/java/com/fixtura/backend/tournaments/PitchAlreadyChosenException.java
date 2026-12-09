package com.fixtura.backend.tournaments;

import com.fixtura.backend.common.ConflictException;

public class PitchAlreadyChosenException extends ConflictException {

    public PitchAlreadyChosenException() {
        super("This pitch is already chosen for the tournament");
    }
}
