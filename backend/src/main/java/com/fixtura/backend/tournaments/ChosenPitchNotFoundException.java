package com.fixtura.backend.tournaments;

import com.fixtura.backend.common.NotFoundException;

public class ChosenPitchNotFoundException extends NotFoundException {

    public ChosenPitchNotFoundException() {
        super("This pitch is not chosen for the tournament");
    }
}
