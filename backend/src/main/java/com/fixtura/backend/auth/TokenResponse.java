package com.fixtura.backend.auth;

public record TokenResponse(String token, String tokenType, long expiresInSeconds) {
}
