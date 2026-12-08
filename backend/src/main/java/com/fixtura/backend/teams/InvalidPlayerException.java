package com.fixtura.backend.teams;

import com.fixtura.backend.common.InvalidRequestException;

public class InvalidPlayerException extends InvalidRequestException {

    public InvalidPlayerException(String message) {
        super(message);
    }
}
