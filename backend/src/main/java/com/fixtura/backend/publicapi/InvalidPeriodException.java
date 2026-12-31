package com.fixtura.backend.publicapi;

import com.fixtura.backend.common.InvalidRequestException;

public class InvalidPeriodException extends InvalidRequestException {

    public InvalidPeriodException(String message) {
        super(message);
    }
}
