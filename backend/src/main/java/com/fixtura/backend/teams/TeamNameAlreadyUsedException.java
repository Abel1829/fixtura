package com.fixtura.backend.teams;

import com.fixtura.backend.common.ConflictException;

public class TeamNameAlreadyUsedException extends ConflictException {

    public TeamNameAlreadyUsedException(String name) {
        super("You already have a team called " + name);
    }
}
