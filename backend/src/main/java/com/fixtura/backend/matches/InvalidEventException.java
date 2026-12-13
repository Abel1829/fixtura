package com.fixtura.backend.matches;

import com.fixtura.backend.common.InvalidRequestException;

public class InvalidEventException extends InvalidRequestException {

    public InvalidEventException(String message) {
        super(message);
    }
}
