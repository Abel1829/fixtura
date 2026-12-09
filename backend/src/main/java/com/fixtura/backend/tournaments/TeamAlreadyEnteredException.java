package com.fixtura.backend.tournaments;

import com.fixtura.backend.common.ConflictException;

public class TeamAlreadyEnteredException extends ConflictException {

    public TeamAlreadyEnteredException() {
        super("This team is already in the tournament");
    }
}
