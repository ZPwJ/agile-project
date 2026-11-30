package io.github.student.agile.integration;

import io.github.student.agile.config.TestConfiguration;
import jakarta.transaction.Transactional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.security.servlet.SecurityAutoConfiguration;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import static io.github.student.agile.exception.dictionary.ExceptionMessages.ISSUE_DOES_NOT_EXISTS;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.SPRINT_DOES_NOT_EXISTS;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Error responses of real controllers and services, end to end.
 */
@Transactional
@AutoConfigureMockMvc
@AutoConfigureTestDatabase
@EnableAutoConfiguration(exclude = SecurityAutoConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, classes = {TestConfiguration.class})
class ErrorResponseIntegrationTest {

    private static final Integer NON_EXISTING_ID = 999_999;

    @Autowired
    private MockMvc mvc;

    @Test
    @WithMockUser
    void getIssueDetails_nonExistingIssue_returns404() throws Exception {
        mvc.perform(get("/api/issue/details/{id}", NON_EXISTING_ID))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)))
                .andExpect(jsonPath("$.message", is(ISSUE_DOES_NOT_EXISTS)))
                .andExpect(jsonPath("$.path", is("/api/issue/details/" + NON_EXISTING_ID)));
    }

    @Test
    @WithMockUser
    void startSprint_nonExistingSprint_returns404() throws Exception {
        mvc.perform(patch("/api/sprint/start/{id}", NON_EXISTING_ID))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)))
                .andExpect(jsonPath("$.message", is(SPRINT_DOES_NOT_EXISTS)));
    }

    @Test
    @WithMockUser
    void getIssueDetails_nonNumericId_returns400() throws Exception {
        mvc.perform(get("/api/issue/details/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.path", is("/api/issue/details/abc")));
    }

    @Test
    @WithMockUser
    void unsupportedHttpMethod_returns405() throws Exception {
        mvc.perform(post("/api/issue/details/{id}", NON_EXISTING_ID))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.status", is(405)));
    }
}
