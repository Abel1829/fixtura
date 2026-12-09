package com.fixtura.backend.teams;

import com.fixtura.backend.common.ConflictException;

public class TeamInUseException extends ConflictException {

    public TeamInUseException() {
        super("The team takes part in a tournament, so it cannot be deleted");
    }
}
