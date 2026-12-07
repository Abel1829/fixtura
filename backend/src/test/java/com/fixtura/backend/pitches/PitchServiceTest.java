package com.fixtura.backend.pitches;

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
class PitchServiceTest {

    @Autowired
    private PitchService service;

    @Autowired
    private UserService userService;

    private Long anna;
    private Long luca;

    @BeforeEach
    void createTwoOrganizers() {
        anna = userService.registerOrganizer("anna@example.com", "secret-password", "Anna").getId();
        luca = userService.registerOrganizer("luca@example.com", "secret-password", "Luca").getId();
    }

    @Test
    void createsAPitchAndRemovesTheSpacesAroundTheText() {
        Pitch pitch = service.create(anna, "  Pitch 1 ", " Campo Rigamonti, Brescia ");

        assertThat(pitch.getId()).isNotNull();
        assertThat(pitch.getOwnerId()).isEqualTo(anna);
        assertThat(pitch.getName()).isEqualTo("Pitch 1");
        assertThat(pitch.getLocationName()).isEqualTo("Campo Rigamonti, Brescia");
    }

    @Test
    void refusesAnEmptyName() {
        assertThatThrownBy(() -> service.create(anna, "   ", "Campo Rigamonti"))
                .isInstanceOf(InvalidPitchException.class);
    }

    @Test
    void refusesANameLongerThan100Characters() {
        assertThatThrownBy(() -> service.create(anna, "a".repeat(101), "Campo Rigamonti"))
                .isInstanceOf(InvalidPitchException.class);
    }

    @Test
    void refusesAnEmptyLocation() {
        assertThatThrownBy(() -> service.create(anna, "Pitch 1", ""))
                .isInstanceOf(InvalidPitchException.class);
    }

    @Test
    void refusesTheSameNameTwiceForOneOrganizerWhateverTheCapitals() {
        service.create(anna, "Pitch 1", "Campo Rigamonti");

        assertThatThrownBy(() -> service.create(anna, "PITCH 1", "Another place"))
                .isInstanceOf(PitchNameAlreadyUsedException.class);
    }

    @Test
    void allowsTwoOrganizersToUseTheSameName() {
        service.create(anna, "Pitch 1", "Campo Rigamonti");

        Pitch pitch = service.create(luca, "Pitch 1", "Campo Sportivo Nord");

        assertThat(pitch.getOwnerId()).isEqualTo(luca);
    }

    @Test
    void listsOnlyThePitchesOfTheOrganizerSortedByName() {
        service.create(anna, "Pitch B", "Place");
        service.create(anna, "Pitch A", "Place");
        service.create(luca, "Pitch C", "Place");

        assertThat(service.list(anna))
                .extracting(Pitch::getName)
                .containsExactly("Pitch A", "Pitch B");
    }

    @Test
    void doesNotFindThePitchOfAnotherOrganizer() {
        Pitch pitch = service.create(anna, "Pitch 1", "Place");

        assertThatThrownBy(() -> service.get(luca, pitch.getId()))
                .isInstanceOf(PitchNotFoundException.class);
    }

    @Test
    void changesTheNameAndTheLocation() {
        Pitch pitch = service.create(anna, "Pitch 1", "Place");

        Pitch changed = service.update(anna, pitch.getId(), "Main pitch", "Stadium road");

        assertThat(changed.getName()).isEqualTo("Main pitch");
        assertThat(changed.getLocationName()).isEqualTo("Stadium road");
    }

    @Test
    void allowsAPitchToKeepItsOwnNameWhenItIsUpdated() {
        Pitch pitch = service.create(anna, "Pitch 1", "Place");

        Pitch changed = service.update(anna, pitch.getId(), "pitch 1", "New place");

        assertThat(changed.getLocationName()).isEqualTo("New place");
    }

    @Test
    void refusesToRenameAPitchToTheNameOfAnotherPitchOfTheSameOrganizer() {
        service.create(anna, "Pitch 1", "Place");
        Pitch second = service.create(anna, "Pitch 2", "Place");

        assertThatThrownBy(() -> service.update(anna, second.getId(), "Pitch 1", "Place"))
                .isInstanceOf(PitchNameAlreadyUsedException.class);
    }

    @Test
    void refusesToChangeThePitchOfAnotherOrganizer() {
        Pitch pitch = service.create(anna, "Pitch 1", "Place");

        assertThatThrownBy(() -> service.update(luca, pitch.getId(), "Stolen", "Place"))
                .isInstanceOf(PitchNotFoundException.class);
    }

    @Test
    void deletesAPitch() {
        Pitch pitch = service.create(anna, "Pitch 1", "Place");

        service.delete(anna, pitch.getId());

        assertThat(service.list(anna)).isEmpty();
    }

    @Test
    void refusesToDeleteThePitchOfAnotherOrganizer() {
        Pitch pitch = service.create(anna, "Pitch 1", "Place");

        assertThatThrownBy(() -> service.delete(luca, pitch.getId()))
                .isInstanceOf(PitchNotFoundException.class);
        assertThat(service.list(anna)).hasSize(1);
    }
}
