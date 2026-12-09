package com.fixtura.backend.tournaments;

import com.fixtura.backend.common.ConflictException;

public class TeamInAnotherTournamentException extends ConflictException {

    public TeamInAnotherTournamentException() {
        super("This team is already in another tournament that is not finished");
    }
}
