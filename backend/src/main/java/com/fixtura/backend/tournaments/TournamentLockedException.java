package com.fixtura.backend.tournaments;

import com.fixtura.backend.common.ConflictException;

public class TournamentLockedException extends ConflictException {

    public TournamentLockedException() {
        super("The tournament has started, so this can no longer be changed");
    }
}
