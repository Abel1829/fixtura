package com.fixtura.backend.matches;

import com.fixtura.backend.common.InvalidRequestException;

public class InvalidMatchException extends InvalidRequestException {

    public InvalidMatchException(String message) {
        super(message);
    }
}
