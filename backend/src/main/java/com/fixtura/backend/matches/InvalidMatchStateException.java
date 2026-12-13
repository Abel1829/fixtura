package com.fixtura.backend.matches;

import com.fixtura.backend.common.ConflictException;

public class InvalidMatchStateException extends ConflictException {

    public InvalidMatchStateException(String message) {
        super(message);
    }
}
