package io.github.student.agile.integration;

import io.github.student.agile.config.TestConfiguration;
import io.github.student.agile.resource.service.UserService;
import jakarta.transaction.Transactional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.security.servlet.SecurityAutoConfiguration;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import static io.github.student.agile.integration.support.ApiErrorExpectations.expectApiError;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.http.HttpStatus.METHOD_NOT_ALLOWED;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * {@code /api/dictionary}: read-only dictionaries loaded by {@code src/test/resources/data.sql}.
 * The endpoints take no input, so the only error path is an unsupported HTTP method.
 * Security is not loaded in this context, so 401/403 are not tested here.
 */
@Transactional
@EnableJpaAuditing
@AutoConfigureMockMvc
@AutoConfigureTestDatabase
@EnableAutoConfiguration(exclude = SecurityAutoConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, classes = {TestConfiguration.class})
class IssueDictionaryRestControllerIntegrationTest {

    private static final String BASE_URL = "/api/dictionary";

    @Autowired
    private MockMvc mvc;

    @MockBean
    private UserService userService;

    @Test
    @WithMockUser(roles = "dev")
    void getIssueTypes_returns200WithAllTypes() throws Exception {
        mvc.perform(get(BASE_URL + "/type"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[*].id", containsInAnyOrder(1, 2, 3)))
                .andExpect(jsonPath("$[*].type", containsInAnyOrder("USER_STORY", "BUG", "TO_DO")));
    }

    @Test
    @WithMockUser(roles = "dev")
    void getIssueStatuses_returns200WithAllStatuses() throws Exception {
        mvc.perform(get(BASE_URL + "/status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(5)))
                .andExpect(jsonPath("$[*].id", containsInAnyOrder(1, 2, 3, 4, 5)))
                .andExpect(jsonPath("$[*].statusName",
                        containsInAnyOrder("TO_DO", "IN_PROGRESS", "CODE_REVIEW", "IN_TESTS", "DONE")));
    }

    @Test
    @WithMockUser(roles = "dev")
    void getIssuePriorities_returns200WithAllPriorities() throws Exception {
        mvc.perform(get(BASE_URL + "/priority"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(5)))
                .andExpect(jsonPath("$[*].id", containsInAnyOrder(1, 2, 3, 4, 5)))
                .andExpect(jsonPath("$[*].priority",
                        containsInAnyOrder("CRITICAL", "HIGH", "MEDIUM", "LOW", "TRIVIAL")));
    }

    @Test
    @WithMockUser(roles = "dev")
    void postToDictionary_returns405WithAllowHeader() throws Exception {
        expectApiError(mvc.perform(post(BASE_URL + "/status")),
                METHOD_NOT_ALLOWED, containsString("POST"), BASE_URL + "/status")
                .andExpect(header().string("Allow", containsString("GET")));
    }
}
