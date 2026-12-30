package com.fixtura.backend.news;

import com.fixtura.backend.support.Accounts;
import com.fixtura.backend.support.Accounts.Session;
import com.fixtura.backend.tournaments.Tournament;
import com.fixtura.backend.tournaments.TournamentRequest;
import com.fixtura.backend.tournaments.TournamentService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class NewsApiTest {

    private static final OffsetDateTime KICKOFF = OffsetDateTime.parse("2027-01-02T10:00:00+01:00");

    @Autowired
    private MockMvc mvc;

    @Autowired
    private TournamentService tournamentService;

    @Autowired
    private NewsService newsService;

    private Accounts accounts;

    @BeforeEach
    void createHelper() {
        accounts = new Accounts(mvc);
    }

    @Test
    void anOrganizerWritesChangesAndDeletesAPost() throws Exception {
        Session anna = accounts.organizer("anna@example.com");

        send(post("/api/news"), anna, "{\"title\": \"  Draw is done  \", \"body\": \"All matches are set.\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Draw is done"))
                .andExpect(jsonPath("$.body").value("All matches are set."))
                .andExpect(jsonPath("$.tournamentId").doesNotExist());

        long id = newsService.list(anna.id()).get(0).getId();

        send(put("/api/news/" + id), anna, "{\"title\": \"Draw moved\", \"body\": \"New day: Sunday.\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Draw moved"));
        send(get("/api/news"), anna, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].body").value("New day: Sunday."));

        send(delete("/api/news/" + id), anna, null).andExpect(status().isNoContent());
        send(get("/api/news/" + id), anna, null).andExpect(status().isNotFound());
    }

    @Test
    void aPostCanBeAboutATournamentOfTheSameOrganizer() throws Exception {
        Session anna = accounts.organizer("anna@example.com");
        Tournament cup = tournamentService.create(anna.id(),
                new TournamentRequest("Winter Cup", "LEAGUE", false, KICKOFF, null, null));

        send(post("/api/news"), anna,
                "{\"title\": \"Cup news\", \"body\": \"Text\", \"tournamentId\": " + cup.getId() + "}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tournamentId").value(cup.getId()));
    }

    @Test
    void refusesATournamentOfAnotherOrganizer() throws Exception {
        Session anna = accounts.organizer("anna@example.com");
        Session luca = accounts.organizer("luca@example.com");
        Tournament cup = tournamentService.create(luca.id(),
                new TournamentRequest("Luca Cup", "LEAGUE", false, KICKOFF, null, null));

        send(post("/api/news"), anna,
                "{\"title\": \"Cup news\", \"body\": \"Text\", \"tournamentId\": " + cup.getId() + "}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("The tournament does not exist or does not belong to you"));
    }

    @Test
    void refusesAnEmptyOrTooLongTitleOrText() throws Exception {
        Session anna = accounts.organizer("anna@example.com");

        send(post("/api/news"), anna, "{\"title\": \"   \", \"body\": \"Text\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("The title must not be empty"));
        send(post("/api/news"), anna, "{\"title\": \"Title\", \"body\": \"\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("The text must not be empty"));
        send(post("/api/news"), anna, "{\"title\": \"" + "a".repeat(151) + "\", \"body\": \"Text\"}")
                .andExpect(status().isBadRequest());
        send(post("/api/news"), anna, "{\"title\": \"Title\", \"body\": \"" + "a".repeat(5001) + "\"}")
                .andExpect(status().isBadRequest());
    }

    @Test
    void onlyOrganizersCanUseTheNewsAddresses() throws Exception {
        Session anna = accounts.organizer("anna@example.com");
        Session marco = accounts.referee(anna, "marco@example.com");
        Session sara = accounts.teamManager(anna, "sara@example.com");

        send(get("/api/news"), null, null).andExpect(status().isUnauthorized());
        send(get("/api/news"), marco, null).andExpect(status().isForbidden());
        send(post("/api/news"), sara, "{\"title\": \"Title\", \"body\": \"Text\"}")
                .andExpect(status().isForbidden());
    }

    @Test
    void anotherOrganizerDoesNotFindThePostAndDoesNotSeeItInTheList() throws Exception {
        Session anna = accounts.organizer("anna@example.com");
        Session luca = accounts.organizer("luca@example.com");
        long id = newsService.create(anna.id(), "Anna's post", "Text", null).getId();

        send(get("/api/news/" + id), luca, null).andExpect(status().isNotFound());
        send(put("/api/news/" + id), luca, "{\"title\": \"Mine now\", \"body\": \"Text\"}")
                .andExpect(status().isNotFound());
        send(delete("/api/news/" + id), luca, null).andExpect(status().isNotFound());
        send(get("/api/news"), luca, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    // A null session sends the request without a token, and a null body sends no body.
    private ResultActions send(MockHttpServletRequestBuilder request, Session session, String body)
            throws Exception {
        if (session != null) {
            request.header("Authorization", session.bearer());
        }
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        return mvc.perform(request);
    }
}
