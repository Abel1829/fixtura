package com.fixtura.backend.identity;

import com.fixtura.backend.common.ConflictException;

public class EmailAlreadyUsedException extends ConflictException {

    public EmailAlreadyUsedException(String email) {
        super("The email " + email + " is already used");
    }
}
