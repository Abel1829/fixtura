package com.fixtura.backend.pitches;

import com.fixtura.backend.common.NotFoundException;

public class PitchNotFoundException extends NotFoundException {

    public PitchNotFoundException() {
        super("The pitch does not exist");
    }
}
