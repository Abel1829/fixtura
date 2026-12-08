package com.fixtura.backend.teams;

import com.fixtura.backend.common.ConflictException;

public class ShirtNumberAlreadyUsedException extends ConflictException {

    public ShirtNumberAlreadyUsedException(int shirtNumber) {
        super("The shirt number " + shirtNumber + " is already used in this team");
    }
}
