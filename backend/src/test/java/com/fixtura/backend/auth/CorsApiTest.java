package com.fixtura.backend.auth;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// The website runs on another address than the API, so the browser first asks if the website may call the API.
@SpringBootTest
@AutoConfigureMockMvc
class CorsApiTest {

    private static final String WEBSITE = "http://localhost:5173";

    @Autowired
    private MockMvc mvc;

    @Test
    void lets​TheWebsiteAskForPermissionToReadThePublicPages() throws Exception {
        mvc.perform(options("/api/public/tournaments")
                        .header("Origin", WEBSITE)
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", WEBSITE));
    }

    @Test
    void lets​TheWebsiteSendTheLoginHeaderToAProtectedAddressAfterAskingForPermission() throws Exception {
        // The permission request itself carries no token, and it must not be refused for that.
        mvc.perform(options("/api/pitches")
                        .header("Origin", WEBSITE)
                        .header("Access-Control-Request-Method", "POST")
                        .header("Access-Control-Request-Headers", "authorization,content-type"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", WEBSITE))
                .andExpect(header().exists("Access-Control-Allow-Headers"));
    }

    @Test
    void allowsTheMethodsThatTheWebsiteUses() throws Exception {
        for (String method : new String[] {"GET", "POST", "PUT", "DELETE"}) {
            mvc.perform(options("/api/tournaments")
                            .header("Origin", WEBSITE)
                            .header("Access-Control-Request-Method", method))
                    .andExpect(status().isOk());
        }
    }

    @Test
    void refusesAWebsiteThatIsNotTheOneOfFixtura() throws Exception {
        mvc.perform(options("/api/public/tournaments")
                        .header("Origin", "http://evil.example.com")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isForbidden());
    }

    @Test
    void sendsThePermissionAlsoWithTheRealAnswer() throws Exception {
        mvc.perform(get("/api/public/tournaments").header("Origin", WEBSITE))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", WEBSITE));
    }

    @Test
    void doesNotAllowCookies() throws Exception {
        mvc.perform(get("/api/public/tournaments").header("Origin", WEBSITE))
                .andExpect(header().doesNotExist("Access-Control-Allow-Credentials"));
    }
}
