package com.fixtura.backend.pitches;

import com.fixtura.backend.support.Accounts;
import com.fixtura.backend.support.Accounts.Session;
import com.jayway.jsonpath.JsonPath;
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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class PitchApiTest {

    @Autowired
    private MockMvc mvc;

    private Accounts accounts;

    @BeforeEach
    void createHelper() {
        accounts = new Accounts(mvc);
    }

    @Test
    void letsAnOrganizerCreateReadChangeAndDeleteAPitch() throws Exception {
        Session anna = accounts.organizer("anna@example.com");

        String created = send(post("/api/pitches"), anna, json("Pitch 1", "Campo Rigamonti"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Pitch 1"))
                .andExpect(jsonPath("$.locationName").value("Campo Rigamonti"))
                .andReturn().getResponse().getContentAsString();
        Number id = JsonPath.read(created, "$.id");

        send(get("/api/pitches/" + id), anna, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Pitch 1"));

        send(put("/api/pitches/" + id), anna, json("Main pitch", "Stadium road"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Main pitch"));

        send(get("/api/pitches"), anna, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));

        send(delete("/api/pitches/" + id), anna, null).andExpect(status().isNoContent());
        send(get("/api/pitches/" + id), anna, null).andExpect(status().isNotFound());
    }

    @Test
    void answersWith400ForAnEmptyNameAnd409ForADuplicate() throws Exception {
        Session anna = accounts.organizer("anna@example.com");

        send(post("/api/pitches"), anna, json("  ", "Place"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("The name must not be empty"));

        send(post("/api/pitches"), anna, json("Pitch 1", "Place")).andExpect(status().isCreated());
        send(post("/api/pitches"), anna, json("pitch 1", "Place")).andExpect(status().isConflict());
    }

    @Test
    void refusesARequestWithoutAToken() throws Exception {
        send(get("/api/pitches"), null, null).andExpect(status().isUnauthorized());
    }

    @Test
    void forbidsARefereeOnEveryPitchAddress() throws Exception {
        Session anna = accounts.organizer("anna@example.com");
        Session marco = accounts.referee(anna, "marco@example.com");

        send(get("/api/pitches"), marco, null).andExpect(status().isForbidden());
        send(post("/api/pitches"), marco, json("Pitch 1", "Place")).andExpect(status().isForbidden());
        send(delete("/api/pitches/1"), marco, null).andExpect(status().isForbidden());
    }

    @Test
    void forbidsATeamManagerOnEveryPitchAddress() throws Exception {
        Session anna = accounts.organizer("anna@example.com");
        Session sara = accounts.teamManager(anna, "sara@example.com");

        send(get("/api/pitches"), sara, null).andExpect(status().isForbidden());
        send(post("/api/pitches"), sara, json("Pitch 1", "Place")).andExpect(status().isForbidden());
        send(delete("/api/pitches/1"), sara, null).andExpect(status().isForbidden());
    }

    @Test
    void showsAnotherOrganizerNothingAboutThePitchesOfAnna() throws Exception {
        Session anna = accounts.organizer("anna@example.com");
        Session luca = accounts.organizer("luca@example.com");
        String created = send(post("/api/pitches"), anna, json("Pitch 1", "Place"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Number id = JsonPath.read(created, "$.id");

        send(get("/api/pitches/" + id), luca, null).andExpect(status().isNotFound());
        send(put("/api/pitches/" + id), luca, json("Stolen", "Place")).andExpect(status().isNotFound());
        send(delete("/api/pitches/" + id), luca, null).andExpect(status().isNotFound());
        send(get("/api/pitches"), luca, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        send(get("/api/pitches/" + id), anna, null).andExpect(status().isOk());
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

    private String json(String name, String locationName) {
        return """
                {"name": "%s", "locationName": "%s"}
                """.formatted(name, locationName);
    }
}
