package com.fixtura.backend.pitches;

import com.fixtura.backend.common.InvalidRequestException;

public class InvalidPitchException extends InvalidRequestException {

    public InvalidPitchException(String message) {
        super(message);
    }
}
