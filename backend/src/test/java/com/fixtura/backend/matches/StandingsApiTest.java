package com.fixtura.backend.matches;

import com.fixtura.backend.support.Accounts;
import com.fixtura.backend.support.Accounts.Session;
import com.fixtura.backend.teams.Team;
import com.fixtura.backend.teams.TeamService;
import com.fixtura.backend.tournaments.Tournament;
import com.fixtura.backend.tournaments.TournamentRequest;
import com.fixtura.backend.tournaments.TournamentService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class StandingsApiTest {

    private static final OffsetDateTime KICKOFF = OffsetDateTime.parse("2027-01-02T10:00:00+01:00");

    @Autowired
    private MockMvc mvc;

    @Autowired
    private TournamentService tournamentService;

    @Autowired
    private TeamService teamService;

    private Accounts accounts;

    @BeforeEach
    void createHelper() {
        accounts = new Accounts(mvc);
    }

    @Test
    void showsTheTableOfALeagueToItsOrganizer() throws Exception {
        Session anna = accounts.organizer("anna@example.com");
        Tournament league = tournamentService.create(anna.id(),
                new TournamentRequest("Winter Cup", "LEAGUE", false, KICKOFF, null, null));
        for (String name : new String[] {"Beta", "Alpha"}) {
            Team team = teamService.create(anna.id(), name, null);
            tournamentService.enterTeam(anna.id(), league.getId(), team.getId(), null);
        }

        mvc.perform(get("/api/tournaments/" + league.getId() + "/standings").header("Authorization", anna.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].position").value(1))
                .andExpect(jsonPath("$[0].teamName").value("Alpha"))
                .andExpect(jsonPath("$[0].points").value(0))
                .andExpect(jsonPath("$[1].teamName").value("Beta"));
    }

    @Test
    void answersWith400ForAKnockout() throws Exception {
        Session anna = accounts.organizer("anna@example.com");
        Tournament knockout = tournamentService.create(anna.id(),
                new TournamentRequest("Cup", "KNOCKOUT", false, KICKOFF, null, null));

        mvc.perform(get("/api/tournaments/" + knockout.getId() + "/standings").header("Authorization", anna.bearer()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Only a league has a table"));
    }

    @Test
    void refusesARequestWithoutATokenAndForbidsRefereeAndTeamManager() throws Exception {
        Session anna = accounts.organizer("anna@example.com");
        Session marco = accounts.referee(anna, "marco@example.com");
        Session sara = accounts.teamManager(anna, "sara@example.com");

        mvc.perform(get("/api/tournaments/1/standings")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/tournaments/1/standings").header("Authorization", marco.bearer()))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/tournaments/1/standings").header("Authorization", sara.bearer()))
                .andExpect(status().isForbidden());
    }

    @Test
    void showsAnotherOrganizerNothingAboutTheTable() throws Exception {
        Session anna = accounts.organizer("anna@example.com");
        Session luca = accounts.organizer("luca@example.com");
        Tournament league = tournamentService.create(anna.id(),
                new TournamentRequest("Winter Cup", "LEAGUE", false, KICKOFF, null, null));

        mvc.perform(get("/api/tournaments/" + league.getId() + "/standings").header("Authorization", luca.bearer()))
                .andExpect(status().isNotFound());
    }
}
