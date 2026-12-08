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
class TeamServiceTest {

    private static final String PASSWORD = "secret-password";

    @Autowired
    private TeamService service;

    @Autowired
    private UserService userService;

    private Long anna;
    private Long luca;
    private Long sara;
    private Long paola;

    @BeforeEach
    void createPeople() {
        anna = userService.registerOrganizer("anna@example.com", PASSWORD, "Anna").getId();
        luca = userService.registerOrganizer("luca@example.com", PASSWORD, "Luca").getId();
        // Sara is a team manager of Anna, and Paola is a team manager of Luca.
        sara = userService.createUserForOrganizer(anna, "sara@example.com", PASSWORD, "Sara", Role.TEAM_MANAGER).getId();
        paola = userService.createUserForOrganizer(luca, "paola@example.com", PASSWORD, "Paola", Role.TEAM_MANAGER).getId();
    }

    @Test
    void createsATeamWithoutAManagerAndTrimsTheName() {
        Team team = service.create(anna, "  Red Lions ", null);

        assertThat(team.getId()).isNotNull();
        assertThat(team.getName()).isEqualTo("Red Lions");
        assertThat(team.getOwnerId()).isEqualTo(anna);
        assertThat(team.getManagerId()).isNull();
    }

    @Test
    void refusesAnEmptyNameAndANameLongerThan100Characters() {
        assertThatThrownBy(() -> service.create(anna, "  ", null)).isInstanceOf(InvalidTeamException.class);
        assertThatThrownBy(() -> service.create(anna, "a".repeat(101), null)).isInstanceOf(InvalidTeamException.class);
    }

    @Test
    void refusesTheSameNameTwiceForOneOrganizerWhateverTheCapitals() {
        service.create(anna, "Red Lions", null);

        assertThatThrownBy(() -> service.create(anna, "RED LIONS", null))
                .isInstanceOf(TeamNameAlreadyUsedException.class);
    }

    @Test
    void allowsTwoOrganizersToUseTheSameName() {
        service.create(anna, "Red Lions", null);

        Team team = service.create(luca, "Red Lions", null);

        assertThat(team.getOwnerId()).isEqualTo(luca);
    }

    @Test
    void assignsATeamManagerOfTheSameOrganizer() {
        Team team = service.create(anna, "Red Lions", sara);

        assertThat(team.getManagerId()).isEqualTo(sara);
    }

    @Test
    void refusesATeamManagerOfAnotherOrganizer() {
        assertThatThrownBy(() -> service.create(anna, "Red Lions", paola))
                .isInstanceOf(InvalidTeamException.class);
    }

    @Test
    void refusesAUserWhoIsNotATeamManager() {
        Long marco = userService.createUserForOrganizer(anna, "marco@example.com", PASSWORD, "Marco", Role.REFEREE).getId();

        assertThatThrownBy(() -> service.create(anna, "Red Lions", marco))
                .isInstanceOf(InvalidTeamException.class);
    }

    @Test
    void refusesAManagerWhoDoesNotExist() {
        assertThatThrownBy(() -> service.create(anna, "Red Lions", 999_999L))
                .isInstanceOf(InvalidTeamException.class);
    }

    @Test
    void refusesOneManagerForTwoTeams() {
        service.create(anna, "Red Lions", sara);

        assertThatThrownBy(() -> service.create(anna, "Blue Wolves", sara))
                .isInstanceOf(TeamManagerAlreadyAssignedException.class);
    }

    @Test
    void letsATeamKeepItsOwnManagerWhenItIsUpdated() {
        Team team = service.create(anna, "Red Lions", sara);

        Team changed = service.update(anna, team.getId(), "Red Lions FC", sara);

        assertThat(changed.getName()).isEqualTo("Red Lions FC");
        assertThat(changed.getManagerId()).isEqualTo(sara);
    }

    @Test
    void takesTheManagerAwayWhenTheManagerIsNull() {
        Team team = service.create(anna, "Red Lions", sara);

        Team changed = service.update(anna, team.getId(), "Red Lions", null);

        assertThat(changed.getManagerId()).isNull();
    }

    @Test
    void listsOnlyTheTeamsOfTheOrganizerSortedByName() {
        service.create(anna, "Team B", null);
        service.create(anna, "Team A", null);
        service.create(luca, "Team C", null);

        assertThat(service.list(anna)).extracting(Team::getName).containsExactly("Team A", "Team B");
    }

    @Test
    void doesNotFindTheTeamOfAnotherOrganizer() {
        Team team = service.create(anna, "Red Lions", null);

        assertThatThrownBy(() -> service.getForOrganizer(luca, team.getId()))
                .isInstanceOf(TeamNotFoundException.class);
        assertThatThrownBy(() -> service.update(luca, team.getId(), "Stolen", null))
                .isInstanceOf(TeamNotFoundException.class);
        assertThatThrownBy(() -> service.delete(luca, team.getId()))
                .isInstanceOf(TeamNotFoundException.class);
    }

    @Test
    void letsTheOrganizerAndTheManagerReachTheTeamAndNobodyElse() {
        Team team = service.create(anna, "Red Lions", sara);

        assertThat(service.getForUser(new CurrentUser(anna, Role.ORGANIZER), team.getId())).isNotNull();
        assertThat(service.getForUser(new CurrentUser(sara, Role.TEAM_MANAGER), team.getId())).isNotNull();

        assertThatThrownBy(() -> service.getForUser(new CurrentUser(luca, Role.ORGANIZER), team.getId()))
                .isInstanceOf(TeamNotFoundException.class);
        assertThatThrownBy(() -> service.getForUser(new CurrentUser(paola, Role.TEAM_MANAGER), team.getId()))
                .isInstanceOf(TeamNotFoundException.class);
        assertThatThrownBy(() -> service.getForUser(new CurrentUser(anna, Role.REFEREE), team.getId()))
                .isInstanceOf(TeamNotFoundException.class);
    }

    @Test
    void showsAManagerTheirOwnTeam() {
        Team team = service.create(anna, "Red Lions", sara);

        assertThat(service.getOfManager(sara).getId()).isEqualTo(team.getId());
        assertThatThrownBy(() -> service.getOfManager(paola)).isInstanceOf(TeamNotFoundException.class);
    }
}
