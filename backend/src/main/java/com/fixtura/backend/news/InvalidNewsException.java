package com.fixtura.backend.news;

import com.fixtura.backend.common.InvalidRequestException;

public class InvalidNewsException extends InvalidRequestException {

    public InvalidNewsException(String message) {
        super(message);
    }
}
