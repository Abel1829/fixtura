package com.fixtura.backend.tournaments;

import com.fixtura.backend.common.NotFoundException;

public class TournamentNotFoundException extends NotFoundException {

    public TournamentNotFoundException() {
        super("The tournament does not exist");
    }
}
