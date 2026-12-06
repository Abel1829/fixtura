package com.fixtura.backend.auth;

import com.fixtura.backend.identity.AppUser;

// What the server tells the outside world about a user. The password hash is never part of it.
public record UserResponse(Long id, String email, String displayName, String role) {

    public static UserResponse from(AppUser user) {
        return new UserResponse(user.getId(), user.getEmail(), user.getDisplayName(), user.getRole().name());
    }
}
