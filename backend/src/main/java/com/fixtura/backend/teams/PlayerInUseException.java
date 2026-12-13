package com.fixtura.backend.teams;

import com.fixtura.backend.common.ConflictException;

public class PlayerInUseException extends ConflictException {

    public PlayerInUseException() {
        super("The player has events in a match, so the player cannot be deleted");
    }
}
