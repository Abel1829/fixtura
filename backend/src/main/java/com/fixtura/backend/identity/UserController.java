package com.fixtura.backend.identity;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Locale;

// The referees and team managers of an organizer. Only an organizer may use these addresses.
@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ORGANIZER')")
    public UserResponse create(@AuthenticationPrincipal Jwt jwt, @RequestBody CreateUserRequest request) {
        Long organizerId = Long.valueOf(jwt.getSubject());
        AppUser user = userService.createUserForOrganizer(
                organizerId, request.email(), request.password(), request.displayName(), parseRole(request.role()));
        return UserResponse.from(user);
    }

    // An organizer only sees the users that they created themselves.
    @GetMapping
    @PreAuthorize("hasRole('ORGANIZER')")
    public List<UserResponse> list(@AuthenticationPrincipal Jwt jwt) {
        Long organizerId = Long.valueOf(jwt.getSubject());
        return userService.listUsersOfOrganizer(organizerId).stream()
                .map(UserResponse::from)
                .toList();
    }

    private Role parseRole(String role) {
        if (role == null) {
            throw new InvalidUserException("The role is not valid");
        }
        try {
            return Role.valueOf(role.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new InvalidUserException("The role is not valid");
        }
    }
}
