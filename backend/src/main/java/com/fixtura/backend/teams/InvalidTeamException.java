package com.fixtura.backend.teams;

import com.fixtura.backend.common.InvalidRequestException;

public class InvalidTeamException extends InvalidRequestException {

    public InvalidTeamException(String message) {
        super(message);
    }
}
