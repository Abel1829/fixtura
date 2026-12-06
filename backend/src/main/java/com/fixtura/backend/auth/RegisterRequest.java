package com.fixtura.backend.auth;

public record RegisterRequest(String email, String password, String displayName) {
}
