package com.fixtura.backend.web;

import com.fixtura.backend.identity.EmailAlreadyUsedException;
import com.fixtura.backend.identity.InvalidCredentialsException;
import com.fixtura.backend.identity.InvalidUserException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

// Turns the errors of the services into HTTP answers with a short message.
@RestControllerAdvice
public class ApiExceptionHandler {

    @ExceptionHandler(InvalidUserException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorResponse invalidUser(InvalidUserException exception) {
        return new ErrorResponse(exception.getMessage());
    }

    @ExceptionHandler(EmailAlreadyUsedException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ErrorResponse emailAlreadyUsed(EmailAlreadyUsedException exception) {
        return new ErrorResponse(exception.getMessage());
    }

    @ExceptionHandler(InvalidCredentialsException.class)
    @ResponseStatus(HttpStatus.UNAUTHORIZED)
    public ErrorResponse invalidCredentials(InvalidCredentialsException exception) {
        return new ErrorResponse(exception.getMessage());
    }
}
