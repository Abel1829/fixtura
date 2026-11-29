package com.fixtura.backend.identity;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// Every test runs inside a transaction that is rolled back at the end,
// so the tests leave no data in the database.
@SpringBootTest
@Transactional
class AppUserRepositoryTest {

    @Autowired
    private AppUserRepository users;

    @Test
    void savesAnOrganizerAndFindsItByEmail() {
        AppUser saved = users.save(
                new AppUser("anna@example.com", "hash", "Anna", Role.ORGANIZER, null));

        Optional<AppUser> found = users.findByEmail("anna@example.com");

        assertThat(found).isPresent();
        assertThat(found.get().getId()).isEqualTo(saved.getId());
        assertThat(found.get().getRole()).isEqualTo(Role.ORGANIZER);
    }

    @Test
    void savesARefereeThatBelongsToAnOrganizer() {
        AppUser organizer = users.save(
                new AppUser("anna@example.com", "hash", "Anna", Role.ORGANIZER, null));

        AppUser referee = users.saveAndFlush(
                new AppUser("marco@example.com", "hash", "Marco", Role.REFEREE, organizer.getId()));

        assertThat(referee.getOrganizerId()).isEqualTo(organizer.getId());
    }

    @Test
    void refusesTwoUsersWithTheSameEmail() {
        users.saveAndFlush(
                new AppUser("anna@example.com", "hash", "Anna", Role.ORGANIZER, null));

        assertThatThrownBy(() -> users.saveAndFlush(
                new AppUser("anna@example.com", "hash", "Another Anna", Role.ORGANIZER, null)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void refusesARefereeWithoutAnOrganizer() {
        assertThatThrownBy(() -> users.saveAndFlush(
                new AppUser("marco@example.com", "hash", "Marco", Role.REFEREE, null)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void refusesAnOrganizerThatBelongsToAnotherOrganizer() {
        AppUser organizer = users.save(
                new AppUser("anna@example.com", "hash", "Anna", Role.ORGANIZER, null));

        assertThatThrownBy(() -> users.saveAndFlush(
                new AppUser("luca@example.com", "hash", "Luca", Role.ORGANIZER, organizer.getId())))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
