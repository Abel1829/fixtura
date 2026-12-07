package com.fixtura.backend.identity;

public record CreateUserRequest(String email, String password, String displayName, String role) {
}
