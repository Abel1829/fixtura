package com.fixtura.backend.identity;

public class InvalidCredentialsException extends RuntimeException {

    public InvalidCredentialsException() {
        super("The email or the password is wrong");
    }
}
