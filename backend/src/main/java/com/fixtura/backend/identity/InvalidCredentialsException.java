package com.fixtura.backend.identity;

import com.fixtura.backend.common.UnauthorizedException;

public class InvalidCredentialsException extends UnauthorizedException {

    public InvalidCredentialsException() {
        super("The email or the password is wrong");
    }
}
