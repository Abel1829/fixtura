package com.fixtura.backend.auth;

public record IssuedToken(String value, long expiresInSeconds) {
}
