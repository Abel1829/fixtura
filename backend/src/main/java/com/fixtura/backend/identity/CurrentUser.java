package com.fixtura.backend.identity;

import org.springframework.security.oauth2.jwt.Jwt;

// The logged-in user, read from the signed token: the id and the role.
public record CurrentUser(Long id, Role role) {

    public static CurrentUser from(Jwt jwt) {
        return new CurrentUser(Long.valueOf(jwt.getSubject()), Role.valueOf(jwt.getClaimAsString("role")));
    }
}
