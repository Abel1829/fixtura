package com.fixtura.backend.demo;

import com.fixtura.backend.identity.UserService;
import com.fixtura.backend.publicapi.PublicBracket;
import com.fixtura.backend.publicapi.PublicMatch;
import com.fixtura.backend.publicapi.PublicRound;
import com.fixtura.backend.publicapi.PublicService;
import com.fixtura.backend.publicapi.PublicTournament;
import com.fixtura.backend.matches.StandingsCalculator.StandingRow;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

// The demo data is loaded inside the transaction of the test, so it is removed again at the end of each test.
@SpringBootTest
@Transactional
class DemoDataServiceTest {

    @Autowired
    private DemoDataService demoData;

    @Autowired
    private PublicService publicService;

    @Autowired
    private UserService userService;

    @Test
    void loadsALeagueAndAKnockoutAndHidesTheDraft() {
        assertThat(demoData.load()).isTrue();

        List<PublicTournament> tournaments = publicService.tournaments();
        assertThat(tournaments).extracting(PublicTournament::name)
                .contains("City League", "Spring Cup")
                .doesNotContain("Next Season");
    }

    @Test
    void loadsOnlyOnce() {
        assertThat(demoData.load()).isTrue();
        int tournaments = publicService.tournaments().size();

        assertThat(demoData.load()).isFalse();

        assertThat(publicService.tournaments()).hasSize(tournaments);
    }

    @Test
    void letsTheDemoUsersLogIn() {
        demoData.load();

        assertThat(userService.authenticate(DemoDataService.ORGANIZER_EMAIL, DemoDataService.PASSWORD)).isNotNull();
        assertThat(userService.authenticate(DemoDataService.REFEREE_ONE_EMAIL, DemoDataService.PASSWORD)).isNotNull();
        assertThat(userService.authenticate(DemoDataService.MANAGER_EMAIL, DemoDataService.PASSWORD)).isNotNull();
    }

    @Test
    void hasAMatchInTheSecondHalfRightNow() {
        demoData.load();

        List<PublicMatch> live = publicService.live();

        assertThat(live).hasSize(1);
        assertThat(live.get(0).tournamentName()).isEqualTo("City League");
        assertThat(live.get(0).status()).isEqualTo("SECOND_HALF");
        assertThat(live.get(0).homeScore()).isEqualTo(2);
        assertThat(live.get(0).awayScore()).isEqualTo(1);
    }

    @Test
    void hasALeagueTableWithTwoMatchesPlayedByEveryTeam() {
        demoData.load();
        Long leagueId = idOf("City League");

        List<StandingRow> table = publicService.standings(leagueId);

        assertThat(table).hasSize(4);
        assertThat(table).allSatisfy(row -> assertThat(row.played()).isEqualTo(2));
    }

    @Test
    void hasAKnockoutWhereBothSemiFinalsAreFinishedAndTheFinalHasItsTeams() {
        demoData.load();
        Long cupId = idOf("Spring Cup");

        PublicBracket bracket = publicService.bracket(cupId);

        assertThat(bracket.rounds()).hasSize(2);
        PublicRound semiFinals = bracket.rounds().get(0);
        assertThat(semiFinals.matches()).allSatisfy(match -> assertThat(match.status()).isEqualTo("FINISHED"));
        // The second semi-final was level, and the away team won on penalties.
        PublicMatch secondSemiFinal = semiFinals.matches().get(1);
        assertThat(secondSemiFinal.homePenalties()).isEqualTo(3);
        assertThat(secondSemiFinal.awayPenalties()).isEqualTo(4);

        PublicMatch finalMatch = bracket.rounds().get(1).matches().get(0);
        assertThat(finalMatch.status()).isEqualTo("SCHEDULED");
        assertThat(finalMatch.homeTeam()).isNotNull();
        assertThat(finalMatch.awayTeam()).isNotNull();
    }

    private Long idOf(String tournamentName) {
        return publicService.tournaments().stream()
                .filter(tournament -> tournament.name().equals(tournamentName))
                .map(PublicTournament::id)
                .findFirst()
                .orElseThrow();
    }
}
