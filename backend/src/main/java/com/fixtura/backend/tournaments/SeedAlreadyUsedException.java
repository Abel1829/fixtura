package com.fixtura.backend.tournaments;

import com.fixtura.backend.common.ConflictException;

public class SeedAlreadyUsedException extends ConflictException {

    public SeedAlreadyUsedException(int seed) {
        super("The seed " + seed + " is already used in this tournament");
    }
}
