package com.fixtura.backend.identity;

import com.fixtura.backend.common.InvalidRequestException;

public class InvalidUserException extends InvalidRequestException {

    public InvalidUserException(String message) {
        super(message);
    }
}
