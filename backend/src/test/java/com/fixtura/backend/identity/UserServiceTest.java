package com.fixtura.backend.identity;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class UserServiceTest {

    private static final String PASSWORD = "secret-password";

    @Autowired
    private UserService service;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void storesAHashAndNotThePassword() {
        AppUser organizer = service.registerOrganizer("anna@example.com", PASSWORD, "Anna");

        assertThat(organizer.getPasswordHash()).isNotEqualTo(PASSWORD);
        assertThat(passwordEncoder.matches(PASSWORD, organizer.getPasswordHash())).isTrue();
        assertThat(passwordEncoder.matches("another-password", organizer.getPasswordHash())).isFalse();
    }

    @Test
    void givesTheSamePasswordADifferentHashEachTime() {
        AppUser anna = service.registerOrganizer("anna@example.com", PASSWORD, "Anna");
        AppUser luca = service.registerOrganizer("luca@example.com", PASSWORD, "Luca");

        assertThat(anna.getPasswordHash()).isNotEqualTo(luca.getPasswordHash());
        assertThat(passwordEncoder.matches(PASSWORD, anna.getPasswordHash())).isTrue();
        assertThat(passwordEncoder.matches(PASSWORD, luca.getPasswordHash())).isTrue();
    }

    @Test
    void registersAnOrganizerWithoutAnOrganizerAboveThem() {
        AppUser organizer = service.registerOrganizer("anna@example.com", PASSWORD, "Anna");

        assertThat(organizer.getRole()).isEqualTo(Role.ORGANIZER);
        assertThat(organizer.getOrganizerId()).isNull();
    }

    @Test
    void savesTheEmailInLowercaseWithoutSpaces() {
        AppUser organizer = service.registerOrganizer("  Anna@Example.COM ", PASSWORD, "Anna");

        assertThat(organizer.getEmail()).isEqualTo("anna@example.com");
    }

    @Test
    void refusesAnEmailThatIsAlreadyUsedEvenWithOtherCapitals() {
        service.registerOrganizer("anna@example.com", PASSWORD, "Anna");

        assertThatThrownBy(() -> service.registerOrganizer("ANNA@example.com", PASSWORD, "Another Anna"))
                .isInstanceOf(EmailAlreadyUsedException.class);
    }

    @Test
    void refusesAnEmailWithoutAnAtSign() {
        assertThatThrownBy(() -> service.registerOrganizer("not-an-email", PASSWORD, "Anna"))
                .isInstanceOf(InvalidUserException.class);
    }

    @Test
    void refusesAShortPassword() {
        assertThatThrownBy(() -> service.registerOrganizer("anna@example.com", "short", "Anna"))
                .isInstanceOf(InvalidUserException.class)
                .hasMessageContaining("at least 8");
    }

    @Test
    void refusesAPasswordThatIsTooLongForBcrypt() {
        String tooLong = "a".repeat(73);

        assertThatThrownBy(() -> service.registerOrganizer("anna@example.com", tooLong, "Anna"))
                .isInstanceOf(InvalidUserException.class);
    }

    @Test
    void refusesAnEmptyName() {
        assertThatThrownBy(() -> service.registerOrganizer("anna@example.com", PASSWORD, "   "))
                .isInstanceOf(InvalidUserException.class);
    }

    @Test
    void refusesANameLongerThan100Characters() {
        String tooLong = "a".repeat(101);

        assertThatThrownBy(() -> service.registerOrganizer("anna@example.com", PASSWORD, tooLong))
                .isInstanceOf(InvalidUserException.class);
    }

    @Test
    void letsAnOrganizerCreateAReferee() {
        AppUser organizer = service.registerOrganizer("anna@example.com", PASSWORD, "Anna");

        AppUser referee = service.createUserForOrganizer(
                organizer.getId(), "marco@example.com", PASSWORD, "Marco", Role.REFEREE);

        assertThat(referee.getRole()).isEqualTo(Role.REFEREE);
        assertThat(referee.getOrganizerId()).isEqualTo(organizer.getId());
    }

    @Test
    void refusesToCreateAnotherOrganizerForAnOrganizer() {
        AppUser organizer = service.registerOrganizer("anna@example.com", PASSWORD, "Anna");

        assertThatThrownBy(() -> service.createUserForOrganizer(
                organizer.getId(), "luca@example.com", PASSWORD, "Luca", Role.ORGANIZER))
                .isInstanceOf(InvalidUserException.class);
    }

    @Test
    void refusesAnOrganizerThatDoesNotExist() {
        assertThatThrownBy(() -> service.createUserForOrganizer(
                999_999L, "marco@example.com", PASSWORD, "Marco", Role.REFEREE))
                .isInstanceOf(InvalidUserException.class);
    }

    @Test
    void refusesARefereeAsTheOrganizerOfAnotherUser() {
        AppUser organizer = service.registerOrganizer("anna@example.com", PASSWORD, "Anna");
        AppUser referee = service.createUserForOrganizer(
                organizer.getId(), "marco@example.com", PASSWORD, "Marco", Role.REFEREE);

        assertThatThrownBy(() -> service.createUserForOrganizer(
                referee.getId(), "sara@example.com", PASSWORD, "Sara", Role.TEAM_MANAGER))
                .isInstanceOf(InvalidUserException.class);
    }

    @Test
    void acceptsTheRightPasswordAndIgnoresCapitalsInTheEmail() {
        AppUser organizer = service.registerOrganizer("anna@example.com", PASSWORD, "Anna");

        AppUser found = service.authenticate("ANNA@example.com", PASSWORD);

        assertThat(found.getId()).isEqualTo(organizer.getId());
    }

    @Test
    void refusesAWrongPassword() {
        service.registerOrganizer("anna@example.com", PASSWORD, "Anna");

        assertThatThrownBy(() -> service.authenticate("anna@example.com", "wrong-password"))
                .isInstanceOf(InvalidCredentialsException.class);
    }

    @Test
    void refusesAnEmailThatDoesNotExistWithTheSameError() {
        assertThatThrownBy(() -> service.authenticate("nobody@example.com", PASSWORD))
                .isInstanceOf(InvalidCredentialsException.class)
                .hasMessage("The email or the password is wrong");
    }

    @Test
    void listsOnlyTheUsersOfOneOrganizer() {
        AppUser anna = service.registerOrganizer("anna@example.com", PASSWORD, "Anna");
        AppUser luca = service.registerOrganizer("luca@example.com", PASSWORD, "Luca");
        service.createUserForOrganizer(anna.getId(), "marco@example.com", PASSWORD, "Marco", Role.REFEREE);
        service.createUserForOrganizer(luca.getId(), "sara@example.com", PASSWORD, "Sara", Role.TEAM_MANAGER);

        assertThat(service.listUsersOfOrganizer(anna.getId()))
                .extracting(AppUser::getEmail)
                .containsExactly("marco@example.com");
    }
}
