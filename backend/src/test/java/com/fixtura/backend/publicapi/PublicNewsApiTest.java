package com.fixtura.backend.publicapi;

import com.fixtura.backend.identity.UserService;
import com.fixtura.backend.matches.ScheduleService;
import com.fixtura.backend.news.NewsService;
import com.fixtura.backend.pitches.Pitch;
import com.fixtura.backend.pitches.PitchService;
import com.fixtura.backend.teams.Team;
import com.fixtura.backend.teams.TeamService;
import com.fixtura.backend.tournaments.Tournament;
import com.fixtura.backend.tournaments.TournamentRequest;
import com.fixtura.backend.tournaments.TournamentService;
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

// The news and the matches of a day, read the way a spectator does: with no token at all.
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class PublicNewsApiTest {

    private static final OffsetDateTime KICKOFF = OffsetDateTime.parse("2027-01-02T10:00:00+01:00");

    @Autowired
    private MockMvc mvc;

    @Autowired
    private UserService userService;

    @Autowired
    private PitchService pitchService;

    @Autowired
    private TeamService teamService;

    @Autowired
    private TournamentService tournamentService;

    @Autowired
    private ScheduleService scheduleService;

    @Autowired
    private NewsService newsService;

    private Long organizerId() {
        return userService.registerOrganizer("anna@example.com", "secret-password", "Anna").getId();
    }

    // A league of two teams with a schedule, so that it is public. The match is on 2 January 2027 at 09:00 UTC.
    private Tournament runningLeague(Long organizerId) {
        Pitch pitch = pitchService.create(organizerId, "Pitch 1", "Campo Rigamonti");
        Team red = teamService.create(organizerId, "Red Lions", null);
        Team blue = teamService.create(organizerId, "Blue Wolves", null);
        Tournament cup = tournamentService.create(organizerId,
                new TournamentRequest("Winter Cup", "LEAGUE", false, KICKOFF, null, null));
        tournamentService.choosePitch(organizerId, cup.getId(), pitch.getId());
        tournamentService.enterTeam(organizerId, cup.getId(), red.getId(), null);
        tournamentService.enterTeam(organizerId, cup.getId(), blue.getId(), null);
        scheduleService.generate(organizerId, cup.getId());
        return cup;
    }

    @Test
    void listsTheLatestNewsFirstWithoutAToken() throws Exception {
        Long anna = organizerId();
        newsService.create(anna, "First post", "Old text", null);
        newsService.create(anna, "Second post", "New text", null);

        mvc.perform(get("/api/public/news"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].title").value("Second post"))
                .andExpect(jsonPath("$[1].title").value("First post"))
                .andExpect(jsonPath("$[0].publishedAt").exists())
                .andExpect(jsonPath("$[0].organizerId").doesNotExist());
    }

    @Test
    void namesTheTournamentOfAPostOnlyWhenSpectatorsCanSeeIt() throws Exception {
        Long anna = organizerId();
        Tournament running = runningLeague(anna);
        Tournament draft = tournamentService.create(anna,
                new TournamentRequest("Secret Cup", "KNOCKOUT", false, KICKOFF, null, null));
        newsService.create(anna, "About the cup", "Text", running.getId());
        newsService.create(anna, "About the draft", "Text", draft.getId());

        mvc.perform(get("/api/public/news"))
                .andExpect(status().isOk())
                // newest first: the post about the draft, which does not show its tournament
                .andExpect(jsonPath("$[0].title").value("About the draft"))
                .andExpect(jsonPath("$[0].tournamentId").doesNotExist())
                .andExpect(jsonPath("$[0].tournamentName").doesNotExist())
                .andExpect(jsonPath("$[1].tournamentId").value(running.getId()))
                .andExpect(jsonPath("$[1].tournamentName").value("Winter Cup"));
    }

    @Test
    void filtersTheNewsByTournamentAndHidesADraftTournament() throws Exception {
        Long anna = organizerId();
        Tournament running = runningLeague(anna);
        Tournament draft = tournamentService.create(anna,
                new TournamentRequest("Secret Cup", "KNOCKOUT", false, KICKOFF, null, null));
        newsService.create(anna, "General", "Text", null);
        newsService.create(anna, "About the cup", "Text", running.getId());

        mvc.perform(get("/api/public/news").param("tournamentId", String.valueOf(running.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].title").value("About the cup"));
        mvc.perform(get("/api/public/news").param("tournamentId", String.valueOf(draft.getId())))
                .andExpect(status().isNotFound());
    }

    @Test
    void showsOnePostAndAnswers404ForAnUnknownOne() throws Exception {
        Long anna = organizerId();
        long id = newsService.create(anna, "Hello", "Text of the post", null).getId();

        mvc.perform(get("/api/public/news/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Hello"))
                .andExpect(jsonPath("$.body").value("Text of the post"));
        mvc.perform(get("/api/public/news/" + (id + 1000)))
                .andExpect(status().isNotFound());
    }

    @Test
    void listsTheMatchesOfOneDayInAllTournaments() throws Exception {
        runningLeague(organizerId());

        mvc.perform(get("/api/public/matches")
                        .param("from", "2027-01-02T00:00:00Z").param("to", "2027-01-03T00:00:00Z"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].tournamentName").value("Winter Cup"))
                .andExpect(jsonPath("$[0].homeTeam").exists());
        // the day before: nothing is played
        mvc.perform(get("/api/public/matches")
                        .param("from", "2027-01-01T00:00:00Z").param("to", "2027-01-02T00:00:00Z"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void refusesAPeriodThatIsBackwardsOrTooLongOrIncomplete() throws Exception {
        mvc.perform(get("/api/public/matches")
                        .param("from", "2027-01-03T00:00:00Z").param("to", "2027-01-02T00:00:00Z"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("The start of the period must be before its end"));
        mvc.perform(get("/api/public/matches")
                        .param("from", "2027-01-01T00:00:00Z").param("to", "2027-06-01T00:00:00Z"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/public/matches").param("from", "2027-01-01T00:00:00Z"))
                .andExpect(status().isBadRequest());
    }
}
