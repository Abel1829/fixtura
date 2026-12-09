package com.fixtura.backend.tournaments;

import com.fixtura.backend.identity.UserService;
import com.fixtura.backend.pitches.Pitch;
import com.fixtura.backend.pitches.PitchInUseException;
import com.fixtura.backend.pitches.PitchNotFoundException;
import com.fixtura.backend.pitches.PitchService;
import com.fixtura.backend.teams.Team;
import com.fixtura.backend.teams.TeamInUseException;
import com.fixtura.backend.teams.TeamNotFoundException;
import com.fixtura.backend.teams.TeamService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class TournamentServiceTest {

    private static final OffsetDateTime KICKOFF = OffsetDateTime.parse("2027-01-02T10:00:00+01:00");

    @Autowired
    private TournamentService service;

    @Autowired
    private TournamentRepository tournamentRepository;

    @Autowired
    private UserService userService;

    @Autowired
    private PitchService pitchService;

    @Autowired
    private TeamService teamService;

    private Long anna;
    private Long luca;
    private Pitch annaPitch;
    private Pitch lucaPitch;
    private Team red;
    private Team blue;
    private Team green;
    private Team lucaTeam;

    @BeforeEach
    void createPeoplePitchesAndTeams() {
        anna = userService.registerOrganizer("anna@example.com", "secret-password", "Anna").getId();
        luca = userService.registerOrganizer("luca@example.com", "secret-password", "Luca").getId();
        annaPitch = pitchService.create(anna, "Pitch 1", "Campo Rigamonti");
        lucaPitch = pitchService.create(luca, "Pitch 1", "Campo Nord");
        red = teamService.create(anna, "Red Lions", null);
        blue = teamService.create(anna, "Blue Wolves", null);
        green = teamService.create(anna, "Green Eagles", null);
        lucaTeam = teamService.create(luca, "Yellow Bees", null);
    }

    // ---------- the tournament ----------

    @Test
    void createsADraftWithTheDefaults() {
        Tournament tournament = service.create(anna, request("  Winter Cup ", "league"));

        assertThat(tournament.getId()).isNotNull();
        assertThat(tournament.getName()).isEqualTo("Winter Cup");
        assertThat(tournament.getFormat()).isEqualTo(TournamentFormat.LEAGUE);
        assertThat(tournament.isDoubleRound()).isFalse();
        assertThat(tournament.getMatchMinutes()).isEqualTo(90);
        assertThat(tournament.getBreakMinutes()).isEqualTo(15);
        assertThat(tournament.getStatus()).isEqualTo(TournamentStatus.DRAFT);
    }

    @Test
    void refusesAnEmptyNameAndANameLongerThan100Characters() {
        assertThatThrownBy(() -> service.create(anna, request("  ", "LEAGUE")))
                .isInstanceOf(InvalidTournamentException.class);
        assertThatThrownBy(() -> service.create(anna, request("a".repeat(101), "LEAGUE")))
                .isInstanceOf(InvalidTournamentException.class);
    }

    @Test
    void refusesAFormatThatDoesNotExistAndAMissingFormat() {
        assertThatThrownBy(() -> service.create(anna, request("Cup", "GROUPS")))
                .isInstanceOf(InvalidTournamentException.class);
        assertThatThrownBy(() -> service.create(anna, request("Cup", null)))
                .isInstanceOf(InvalidTournamentException.class);
    }

    @Test
    void refusesADoubleRoundInAKnockoutButAllowsItInALeague() {
        TournamentRequest knockout = new TournamentRequest("Cup", "KNOCKOUT", true, KICKOFF, null, null);
        TournamentRequest league = new TournamentRequest("League", "LEAGUE", true, KICKOFF, null, null);

        assertThatThrownBy(() -> service.create(anna, knockout)).isInstanceOf(InvalidTournamentException.class);
        assertThat(service.create(anna, league).isDoubleRound()).isTrue();
    }

    @Test
    void refusesAMissingFirstKickoff() {
        TournamentRequest noKickoff = new TournamentRequest("Cup", "LEAGUE", false, null, null, null);

        assertThatThrownBy(() -> service.create(anna, noKickoff)).isInstanceOf(InvalidTournamentException.class);
    }

    @Test
    void refusesMatchAndBreakTimesOutsideTheRange() {
        assertThatThrownBy(() -> service.create(anna,
                new TournamentRequest("Cup", "LEAGUE", false, KICKOFF, 5, null)))
                .isInstanceOf(InvalidTournamentException.class);
        assertThatThrownBy(() -> service.create(anna,
                new TournamentRequest("Cup", "LEAGUE", false, KICKOFF, 181, null)))
                .isInstanceOf(InvalidTournamentException.class);
        assertThatThrownBy(() -> service.create(anna,
                new TournamentRequest("Cup", "LEAGUE", false, KICKOFF, null, -1)))
                .isInstanceOf(InvalidTournamentException.class);
        assertThatThrownBy(() -> service.create(anna,
                new TournamentRequest("Cup", "LEAGUE", false, KICKOFF, null, 121)))
                .isInstanceOf(InvalidTournamentException.class);
    }

    @Test
    void refusesTheSameNameTwiceForOneOrganizerButNotForTwo() {
        service.create(anna, request("Winter Cup", "LEAGUE"));

        assertThatThrownBy(() -> service.create(anna, request("WINTER CUP", "KNOCKOUT")))
                .isInstanceOf(TournamentNameAlreadyUsedException.class);
        assertThat(service.create(luca, request("Winter Cup", "LEAGUE")).getOrganizerId()).isEqualTo(luca);
    }

    @Test
    void changesTheTournamentWhileItIsADraft() {
        Tournament tournament = service.create(anna, request("Winter Cup", "LEAGUE"));

        Tournament changed = service.update(anna, tournament.getId(),
                new TournamentRequest("Spring Cup", "KNOCKOUT", false, KICKOFF.plusDays(30), 60, 10));

        assertThat(changed.getName()).isEqualTo("Spring Cup");
        assertThat(changed.getFormat()).isEqualTo(TournamentFormat.KNOCKOUT);
        assertThat(changed.getMatchMinutes()).isEqualTo(60);
    }

    @Test
    void doesNotFindTheTournamentOfAnotherOrganizer() {
        Tournament tournament = service.create(anna, request("Winter Cup", "LEAGUE"));

        assertThatThrownBy(() -> service.get(luca, tournament.getId()))
                .isInstanceOf(TournamentNotFoundException.class);
        assertThatThrownBy(() -> service.update(luca, tournament.getId(), request("Stolen", "LEAGUE")))
                .isInstanceOf(TournamentNotFoundException.class);
        assertThatThrownBy(() -> service.delete(luca, tournament.getId()))
                .isInstanceOf(TournamentNotFoundException.class);
    }

    @Test
    void listsOnlyTheTournamentsOfTheOrganizer() {
        service.create(anna, request("B Cup", "LEAGUE"));
        service.create(anna, request("A Cup", "LEAGUE"));
        service.create(luca, request("C Cup", "LEAGUE"));

        assertThat(service.list(anna)).extracting(Tournament::getName).containsExactly("A Cup", "B Cup");
    }

    // ---------- the pitches ----------

    @Test
    void choosesPitchesOfTheOrganizerAndListsThemByName() {
        Tournament tournament = service.create(anna, request("Winter Cup", "LEAGUE"));
        Pitch second = pitchService.create(anna, "Another pitch", "Stadium road");

        service.choosePitch(anna, tournament.getId(), annaPitch.getId());
        service.choosePitch(anna, tournament.getId(), second.getId());

        assertThat(service.listPitches(anna, tournament.getId()))
                .extracting(ChosenPitch::name)
                .containsExactly("Another pitch", "Pitch 1");
    }

    @Test
    void doesNotLetAnOrganizerChooseThePitchOfSomebodyElse() {
        Tournament tournament = service.create(anna, request("Winter Cup", "LEAGUE"));

        assertThatThrownBy(() -> service.choosePitch(anna, tournament.getId(), lucaPitch.getId()))
                .isInstanceOf(PitchNotFoundException.class);
    }

    @Test
    void refusesTheSamePitchTwice() {
        Tournament tournament = service.create(anna, request("Winter Cup", "LEAGUE"));
        service.choosePitch(anna, tournament.getId(), annaPitch.getId());

        assertThatThrownBy(() -> service.choosePitch(anna, tournament.getId(), annaPitch.getId()))
                .isInstanceOf(PitchAlreadyChosenException.class);
    }

    @Test
    void removesAChosenPitchAndRefusesOneThatWasNeverChosen() {
        Tournament tournament = service.create(anna, request("Winter Cup", "LEAGUE"));
        service.choosePitch(anna, tournament.getId(), annaPitch.getId());

        service.removePitch(anna, tournament.getId(), annaPitch.getId());

        assertThat(service.listPitches(anna, tournament.getId())).isEmpty();
        assertThatThrownBy(() -> service.removePitch(anna, tournament.getId(), annaPitch.getId()))
                .isInstanceOf(ChosenPitchNotFoundException.class);
    }

    @Test
    void refusesToDeleteAPitchThatATournamentUses() {
        Tournament tournament = service.create(anna, request("Winter Cup", "LEAGUE"));
        service.choosePitch(anna, tournament.getId(), annaPitch.getId());

        assertThatThrownBy(() -> pitchService.delete(anna, annaPitch.getId()))
                .isInstanceOf(PitchInUseException.class);
    }

    // ---------- the teams ----------

    @Test
    void entersTeamsWithTheNextSeedEachTime() {
        Tournament tournament = service.create(anna, request("Winter Cup", "KNOCKOUT"));

        service.enterTeam(anna, tournament.getId(), red.getId(), null);
        service.enterTeam(anna, tournament.getId(), blue.getId(), null);
        service.enterTeam(anna, tournament.getId(), green.getId(), null);

        assertThat(service.listEntries(anna, tournament.getId()))
                .extracting(EnteredTeam::teamName, EnteredTeam::seed)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple("Red Lions", 1),
                        org.assertj.core.groups.Tuple.tuple("Blue Wolves", 2),
                        org.assertj.core.groups.Tuple.tuple("Green Eagles", 3));
    }

    @Test
    void doesNotLetAnOrganizerEnterTheTeamOfSomebodyElse() {
        Tournament tournament = service.create(anna, request("Winter Cup", "LEAGUE"));

        assertThatThrownBy(() -> service.enterTeam(anna, tournament.getId(), lucaTeam.getId(), null))
                .isInstanceOf(TeamNotFoundException.class);
    }

    @Test
    void refusesTheSameTeamTwiceInOneTournament() {
        Tournament tournament = service.create(anna, request("Winter Cup", "LEAGUE"));
        service.enterTeam(anna, tournament.getId(), red.getId(), null);

        assertThatThrownBy(() -> service.enterTeam(anna, tournament.getId(), red.getId(), null))
                .isInstanceOf(TeamAlreadyEnteredException.class);
    }

    @Test
    void refusesATeamThatIsInAnotherTournamentUntilThatOneIsFinished() {
        Tournament first = service.create(anna, request("Winter Cup", "LEAGUE"));
        Tournament second = service.create(anna, request("Spring Cup", "LEAGUE"));
        service.enterTeam(anna, first.getId(), red.getId(), null);

        assertThatThrownBy(() -> service.enterTeam(anna, second.getId(), red.getId(), null))
                .isInstanceOf(TeamInAnotherTournamentException.class);

        first.changeStatus(TournamentStatus.FINISHED);
        tournamentRepository.saveAndFlush(first);

        assertThat(service.enterTeam(anna, second.getId(), red.getId(), null).getTeamId()).isEqualTo(red.getId());
    }

    @Test
    void usesAGivenSeedAndRefusesASeedThatIsUsedOrTooSmall() {
        Tournament tournament = service.create(anna, request("Winter Cup", "KNOCKOUT"));

        Entry entry = service.enterTeam(anna, tournament.getId(), red.getId(), 5);

        assertThat(entry.getSeed()).isEqualTo(5);
        assertThatThrownBy(() -> service.enterTeam(anna, tournament.getId(), blue.getId(), 5))
                .isInstanceOf(SeedAlreadyUsedException.class);
        assertThatThrownBy(() -> service.enterTeam(anna, tournament.getId(), blue.getId(), 0))
                .isInstanceOf(InvalidTournamentException.class);
    }

    @Test
    void removesAnEntryAndRefusesOneThatDoesNotExist() {
        Tournament tournament = service.create(anna, request("Winter Cup", "LEAGUE"));
        Entry entry = service.enterTeam(anna, tournament.getId(), red.getId(), null);

        service.removeEntry(anna, tournament.getId(), entry.getId());

        assertThat(service.listEntries(anna, tournament.getId())).isEmpty();
        assertThatThrownBy(() -> service.removeEntry(anna, tournament.getId(), entry.getId()))
                .isInstanceOf(EntryNotFoundException.class);
    }

    @Test
    void refusesToDeleteATeamThatIsInATournament() {
        Tournament tournament = service.create(anna, request("Winter Cup", "LEAGUE"));
        service.enterTeam(anna, tournament.getId(), red.getId(), null);

        assertThatThrownBy(() -> teamService.delete(anna, red.getId()))
                .isInstanceOf(TeamInUseException.class);
    }

    // ---------- when the tournament has started ----------

    @Test
    void refusesEveryChangeOnceTheTournamentIsRunning() {
        Tournament tournament = service.create(anna, request("Winter Cup", "LEAGUE"));
        tournament.changeStatus(TournamentStatus.RUNNING);
        tournamentRepository.saveAndFlush(tournament);
        Long id = tournament.getId();

        assertThatThrownBy(() -> service.update(anna, id, request("Other", "LEAGUE")))
                .isInstanceOf(TournamentLockedException.class);
        assertThatThrownBy(() -> service.choosePitch(anna, id, annaPitch.getId()))
                .isInstanceOf(TournamentLockedException.class);
        assertThatThrownBy(() -> service.enterTeam(anna, id, red.getId(), null))
                .isInstanceOf(TournamentLockedException.class);
        assertThatThrownBy(() -> service.delete(anna, id))
                .isInstanceOf(TournamentLockedException.class);
    }

    @Test
    void letsTheTeamBeDeletedAfterItsTournamentIsDeleted() {
        Tournament tournament = service.create(anna, request("Winter Cup", "LEAGUE"));
        service.enterTeam(anna, tournament.getId(), red.getId(), null);
        service.choosePitch(anna, tournament.getId(), annaPitch.getId());

        service.delete(anna, tournament.getId());
        teamService.delete(anna, red.getId());
        pitchService.delete(anna, annaPitch.getId());

        assertThat(service.list(anna)).isEmpty();
    }

    private TournamentRequest request(String name, String format) {
        return new TournamentRequest(name, format, false, KICKOFF, null, null);
    }
}
