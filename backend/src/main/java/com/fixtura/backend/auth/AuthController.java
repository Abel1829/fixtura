package com.fixtura.backend.auth;

import com.fixtura.backend.identity.AppUser;
import com.fixtura.backend.identity.UserResponse;
import com.fixtura.backend.identity.UserService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UserService userService;
    private final TokenService tokenService;

    public AuthController(UserService userService, TokenService tokenService) {
        this.userService = userService;
        this.tokenService = tokenService;
    }

    // Anyone can register as an organizer. Referees and team managers are created by an organizer.
    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse register(@RequestBody RegisterRequest request) {
        AppUser user = userService.registerOrganizer(request.email(), request.password(), request.displayName());
        return UserResponse.from(user);
    }

    @PostMapping("/login")
    public TokenResponse login(@RequestBody LoginRequest request) {
        AppUser user = userService.authenticate(request.email(), request.password());
        IssuedToken token = tokenService.issue(user);
        return new TokenResponse(token.value(), "Bearer", token.expiresInSeconds());
    }
}
