package com.fixtura.backend.tournaments;

import com.fixtura.backend.common.ConflictException;

public class TournamentNameAlreadyUsedException extends ConflictException {

    public TournamentNameAlreadyUsedException(String name) {
        super("You already have a tournament called " + name);
    }
}
