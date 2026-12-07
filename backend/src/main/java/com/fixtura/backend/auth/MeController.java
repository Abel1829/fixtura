package com.fixtura.backend.auth;

import com.fixtura.backend.identity.UserResponse;
import com.fixtura.backend.identity.UserService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class MeController {

    private final UserService userService;

    public MeController(UserService userService) {
        this.userService = userService;
    }

    // Shows who is logged in. The user id is the subject of the token.
    @GetMapping("/api/me")
    public UserResponse me(@AuthenticationPrincipal Jwt jwt) {
        return UserResponse.from(userService.getById(Long.valueOf(jwt.getSubject())));
    }
}
