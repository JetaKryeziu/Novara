package com.novara.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.regex.Pattern;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class HomeControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void anonymousPreviewLinksToLoginAndUsesLocalAssets() throws Exception {
        mockMvc.perform(get("/").param("accountEmail", "forged@example.test"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("href=\"/login\"")))
                .andExpect(content().string(not(containsString("forged@example.test"))))
                .andExpect(content().string(not(containsString("action=\"/logout\""))))
                .andExpect(content().string(containsString("Materials")))
                .andExpect(content().string(containsString("Galaxy")))
                .andExpect(content().string(containsString("Playtime")))
                .andExpect(content().string(containsString("Planned")));
        for (String asset : new String[]{"/css/bootstrap-5.3.9/bootstrap.min.css", "/css/novara.css", "/images/orbit.svg"}) {
            mockMvc.perform(get(asset)).andExpect(status().isOk());
        }
    }

    @Test
    @WithMockUser(username = "learner@example.test", roles = "STUDENT")
    void signedInPreviewUsesPrincipalAndPostsLogoutWithRenderedCsrfToken() throws Exception {
        var session = new MockHttpSession();
        String html = mockMvc.perform(get("/").session(session).param("accountEmail", "forged@example.test"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("learner@example.test")))
                .andExpect(content().string(not(containsString("forged@example.test"))))
                .andExpect(content().string(not(containsString("href=\"/login\""))))
                .andExpect(content().string(containsString("action=\"/logout\"")))
                .andExpect(content().string(containsString("method=\"post\"")))
                .andReturn().getResponse().getContentAsString();
        var csrf = Pattern.compile("name=\"_csrf\"[^>]*value=\"([^\"]+)\"").matcher(html);
        assertTrue(csrf.find());
        mockMvc.perform(post("/logout").session(session).param("_csrf", csrf.group(1)))
                .andExpect(redirectedUrl("/login?logout"));
        assertTrue(session.isInvalid());
    }

    @Test
    @WithMockUser
    void homePageLoadsSuccessfully() throws Exception {

        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(view().name("index"))
                .andExpect(model().attribute("title", "Novara"))
                .andExpect(content().string(containsString("Explore. Learn. Play.")));
    }
}
