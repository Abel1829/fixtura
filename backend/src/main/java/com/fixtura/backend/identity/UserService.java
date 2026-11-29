package com.fixtura.backend.identity;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

@Service
public class UserService {

    static final int MIN_PASSWORD_LENGTH = 8;
    // BCrypt only reads the first 72 bytes of a password.
    static final int MAX_PASSWORD_BYTES = 72;
    static final int MAX_NAME_LENGTH = 100;

    private final AppUserRepository users;
    private final PasswordEncoder passwordEncoder;

    public UserService(AppUserRepository users, PasswordEncoder passwordEncoder) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public AppUser registerOrganizer(String email, String password, String displayName) {
        return save(email, password, displayName, Role.ORGANIZER, null);
    }

    @Transactional
    public AppUser createUserForOrganizer(Long organizerId, String email, String password,
                                          String displayName, Role role) {
        if (role != Role.REFEREE && role != Role.TEAM_MANAGER) {
            throw new InvalidUserException("An organizer can only create referees and team managers");
        }
        if (organizerId == null) {
            throw new InvalidUserException("The organizer is missing");
        }
        AppUser organizer = users.findById(organizerId)
                .filter(user -> user.getRole() == Role.ORGANIZER)
                .orElseThrow(() -> new InvalidUserException("The organizer does not exist"));

        return save(email, password, displayName, role, organizer.getId());
    }

    private AppUser save(String email, String password, String displayName,
                         Role role, Long organizerId) {
        String cleanEmail = cleanEmail(email);
        String cleanName = cleanName(displayName);
        checkPassword(password);

        if (users.existsByEmail(cleanEmail)) {
            throw new EmailAlreadyUsedException(cleanEmail);
        }

        String hash = passwordEncoder.encode(password);
        return users.save(new AppUser(cleanEmail, hash, cleanName, role, organizerId));
    }

    // Emails are saved in lowercase, so "Anna@x.com" and "anna@x.com" are the same user.
    private String cleanEmail(String email) {
        if (email == null || email.isBlank() || !email.contains("@")) {
            throw new InvalidUserException("The email is not valid");
        }
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private String cleanName(String displayName) {
        if (displayName == null || displayName.isBlank()) {
            throw new InvalidUserException("The name must not be empty");
        }
        String cleanName = displayName.trim();
        if (cleanName.length() > MAX_NAME_LENGTH) {
            throw new InvalidUserException("The name must have at most " + MAX_NAME_LENGTH + " characters");
        }
        return cleanName;
    }

    private void checkPassword(String password) {
        if (password == null || password.length() < MIN_PASSWORD_LENGTH) {
            throw new InvalidUserException(
                    "The password must have at least " + MIN_PASSWORD_LENGTH + " characters");
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
            throw new InvalidUserException("The password is too long");
        }
    }
}
