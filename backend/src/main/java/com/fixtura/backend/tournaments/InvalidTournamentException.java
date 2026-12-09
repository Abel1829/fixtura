package com.fixtura.backend.tournaments;

import com.fixtura.backend.common.InvalidRequestException;

public class InvalidTournamentException extends InvalidRequestException {

    public InvalidTournamentException(String message) {
        super(message);
    }
}
