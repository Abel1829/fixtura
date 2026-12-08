package com.fixtura.backend.teams;

import com.fixtura.backend.identity.CurrentUser;
import com.fixtura.backend.identity.Role;
import com.fixtura.backend.identity.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class PlayerServiceTest {

    private static final String PASSWORD = "secret-password";

    @Autowired
    private PlayerService service;

    @Autowired
    private TeamService teamService;

    @Autowired
    private UserService userService;

    private CurrentUser anna;
    private CurrentUser luca;
    private CurrentUser sara;
    private CurrentUser paola;
    private Team redLions;
    private Team blueWolves;

    @BeforeEach
    void createPeopleAndTeams() {
        Long annaId = userService.registerOrganizer("anna@example.com", PASSWORD, "Anna").getId();
        Long lucaId = userService.registerOrganizer("luca@example.com", PASSWORD, "Luca").getId();
        Long saraId = userService.createUserForOrganizer(annaId, "sara@example.com", PASSWORD, "Sara", Role.TEAM_MANAGER).getId();
        Long paolaId = userService.createUserForOrganizer(annaId, "paola@example.com", PASSWORD, "Paola", Role.TEAM_MANAGER).getId();

        anna = new CurrentUser(annaId, Role.ORGANIZER);
        luca = new CurrentUser(lucaId, Role.ORGANIZER);
        sara = new CurrentUser(saraId, Role.TEAM_MANAGER);
        paola = new CurrentUser(paolaId, Role.TEAM_MANAGER);

        // Sara manages Red Lions and Paola manages Blue Wolves. Both teams belong to Anna.
        redLions = teamService.create(annaId, "Red Lions", saraId);
        blueWolves = teamService.create(annaId, "Blue Wolves", paolaId);
    }

    @Test
    void letsTheOrganizerAddAPlayerAndTrimsTheName() {
        Player player = service.add(anna, redLions.getId(), "  Marco Rossi ", 9);

        assertThat(player.getId()).isNotNull();
        assertThat(player.getTeamId()).isEqualTo(redLions.getId());
        assertThat(player.getFullName()).isEqualTo("Marco Rossi");
        assertThat(player.getShirtNumber()).isEqualTo(9);
    }

    @Test
    void letsTheTeamManagerAddAPlayerToTheirOwnTeam() {
        Player player = service.add(sara, redLions.getId(), "Marco Rossi", 9);

        assertThat(player.getTeamId()).isEqualTo(redLions.getId());
    }

    @Test
    void doesNotLetATeamManagerReachAnotherTeam() {
        assertThatThrownBy(() -> service.add(sara, blueWolves.getId(), "Marco Rossi", 9))
                .isInstanceOf(TeamNotFoundException.class);
        assertThatThrownBy(() -> service.list(sara, blueWolves.getId()))
                .isInstanceOf(TeamNotFoundException.class);
    }

    @Test
    void doesNotLetAnotherOrganizerReachTheTeam() {
        assertThatThrownBy(() -> service.add(luca, redLions.getId(), "Marco Rossi", 9))
                .isInstanceOf(TeamNotFoundException.class);
    }

    @Test
    void refusesTheSameShirtNumberTwiceInOneTeam() {
        service.add(anna, redLions.getId(), "Marco Rossi", 9);

        assertThatThrownBy(() -> service.add(anna, redLions.getId(), "Luigi Bianchi", 9))
                .isInstanceOf(ShirtNumberAlreadyUsedException.class);
    }

    @Test
    void allowsTheSameShirtNumberInAnotherTeam() {
        service.add(anna, redLions.getId(), "Marco Rossi", 9);

        Player player = service.add(anna, blueWolves.getId(), "Luigi Bianchi", 9);

        assertThat(player.getTeamId()).isEqualTo(blueWolves.getId());
    }

    @Test
    void refusesAShirtNumberOutsideTheRangeAndAMissingNumber() {
        assertThatThrownBy(() -> service.add(anna, redLions.getId(), "Marco Rossi", 0))
                .isInstanceOf(InvalidPlayerException.class);
        assertThatThrownBy(() -> service.add(anna, redLions.getId(), "Marco Rossi", 100))
                .isInstanceOf(InvalidPlayerException.class);
        assertThatThrownBy(() -> service.add(anna, redLions.getId(), "Marco Rossi", null))
                .isInstanceOf(InvalidPlayerException.class);
    }

    @Test
    void refusesAnEmptyNameAndANameLongerThan100Characters() {
        assertThatThrownBy(() -> service.add(anna, redLions.getId(), "  ", 9))
                .isInstanceOf(InvalidPlayerException.class);
        assertThatThrownBy(() -> service.add(anna, redLions.getId(), "a".repeat(101), 9))
                .isInstanceOf(InvalidPlayerException.class);
    }

    @Test
    void listsThePlayersSortedByShirtNumber() {
        service.add(anna, redLions.getId(), "Third", 30);
        service.add(anna, redLions.getId(), "First", 1);
        service.add(anna, redLions.getId(), "Second", 10);
        service.add(anna, blueWolves.getId(), "Other team", 5);

        assertThat(service.list(anna, redLions.getId()))
                .extracting(Player::getFullName)
                .containsExactly("First", "Second", "Third");
    }

    @Test
    void changesAPlayerAndLetsThePlayerKeepTheirOwnNumber() {
        Player player = service.add(anna, redLions.getId(), "Marco Rossi", 9);

        Player changed = service.update(anna, redLions.getId(), player.getId(), "Marco Verdi", 9);

        assertThat(changed.getFullName()).isEqualTo("Marco Verdi");
        assertThat(changed.getShirtNumber()).isEqualTo(9);
    }

    @Test
    void refusesToGiveAPlayerTheNumberOfAnotherPlayer() {
        service.add(anna, redLions.getId(), "Marco Rossi", 9);
        Player second = service.add(anna, redLions.getId(), "Luigi Bianchi", 10);

        assertThatThrownBy(() -> service.update(anna, redLions.getId(), second.getId(), "Luigi Bianchi", 9))
                .isInstanceOf(ShirtNumberAlreadyUsedException.class);
    }

    @Test
    void doesNotFindAPlayerThroughTheWrongTeam() {
        Player player = service.add(anna, redLions.getId(), "Marco Rossi", 9);

        assertThatThrownBy(() -> service.update(anna, blueWolves.getId(), player.getId(), "Marco", 9))
                .isInstanceOf(PlayerNotFoundException.class);
        assertThatThrownBy(() -> service.delete(anna, blueWolves.getId(), player.getId()))
                .isInstanceOf(PlayerNotFoundException.class);
    }

    @Test
    void deletesAPlayer() {
        Player player = service.add(sara, redLions.getId(), "Marco Rossi", 9);

        service.delete(sara, redLions.getId(), player.getId());

        assertThat(service.list(sara, redLions.getId())).isEmpty();
    }
}
