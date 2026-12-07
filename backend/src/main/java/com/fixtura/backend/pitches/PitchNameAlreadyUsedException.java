package com.fixtura.backend.pitches;

import com.fixtura.backend.common.ConflictException;

public class PitchNameAlreadyUsedException extends ConflictException {

    public PitchNameAlreadyUsedException(String name) {
        super("You already have a pitch called " + name);
    }
}
