package com.fixtura.backend.identity;

public class EmailAlreadyUsedException extends RuntimeException {

    public EmailAlreadyUsedException(String email) {
        super("The email " + email + " is already used");
    }
}
