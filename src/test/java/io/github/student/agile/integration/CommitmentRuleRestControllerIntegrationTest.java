package io.github.student.agile.integration;

import io.github.student.agile.config.TestConfiguration;
import io.github.student.agile.integration.support.IntegrationTestData;
import io.github.student.agile.resource.domain.CommitmentRule;
import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.repository.CommitmentRuleRepository;
import io.github.student.agile.resource.repository.ProjectRepository;
import io.github.student.agile.resource.service.UserService;
import jakarta.persistence.PersistenceException;
import jakarta.transaction.Transactional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.security.servlet.SecurityAutoConfiguration;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import static io.github.student.agile.builder.CommitmentRuleBuilder.ANOTHER_RULE_NAME;
import static io.github.student.agile.builder.CommitmentRuleBuilder.RULE_NAME;
import static io.github.student.agile.builder.CommitmentRuleBuilder.UPDATED_RULE_NAME;
import static io.github.student.agile.builder.UserBuilder.createCurrentLoggedInUser;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.COMMITMENT_RULE_DOES_NOT_EXISTS;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.PROJECT_DOES_NOT_EXISTS;
import static io.github.student.agile.integration.support.ApiErrorExpectations.expectApiError;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.mockito.Mockito.when;
import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.NOT_FOUND;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * {@code /api/commitment/dod} (Definition of Done rules of a project) end to end.
 * Security is not loaded in this context, so 401/403 from roles are not tested here.
 */
@Transactional
@EnableJpaAuditing
@AutoConfigureMockMvc
@AutoConfigureTestDatabase
@Import(IntegrationTestData.class)
@EnableAutoConfiguration(exclude = SecurityAutoConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, classes = {TestConfiguration.class})
class CommitmentRuleRestControllerIntegrationTest {

    private static final String BASE_URL = "/api/commitment/dod";
    private static final Integer NON_EXISTING_ID = 999_999;

    @Autowired
    private MockMvc mvc;

    @Autowired
    private IntegrationTestData data;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private CommitmentRuleRepository ruleRepository;

    @MockBean
    private UserService userService;

    private Project project;

    @BeforeEach
    void setUp() {
        when(userService.getCurrentLoggedUser()).thenReturn(createCurrentLoggedInUser());
        project = data.project();
    }

    // --- GET /project/{projectID} ---

    @Test
    @WithMockUser(roles = "po")
    void getRules_returns200WithRulesOfProjectOnly() throws Exception {
        data.rule(project, RULE_NAME);
        data.rule(project, ANOTHER_RULE_NAME);
        data.rule(data.project(), UPDATED_RULE_NAME);

        mvc.perform(get(BASE_URL + "/project/{projectID}", project.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[*].ruleName", containsInAnyOrder(RULE_NAME, ANOTHER_RULE_NAME)));
    }

    @Test
    @WithMockUser(roles = "po")
    void getRules_nonExistingProject_returns404() throws Exception {
        expectApiError(mvc.perform(get(BASE_URL + "/project/{projectID}", NON_EXISTING_ID)),
                NOT_FOUND, PROJECT_DOES_NOT_EXISTS, BASE_URL + "/project/" + NON_EXISTING_ID);
    }

    // --- POST /project/{projectID}/rule?rule= ---

    /** Current behaviour: the created rule is returned with 200, not 201. */
    @Test
    @WithMockUser(roles = "po")
    void defineRule_returns200AndAddsRuleToProject() throws Exception {
        mvc.perform(post(BASE_URL + "/project/{projectID}/rule", project.getId()).param("rule", RULE_NAME))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ruleID", notNullValue()))
                .andExpect(jsonPath("$.ruleName", is(RULE_NAME)));

        data.flushAndClear();
        assertThat(reloadProject().getDod()).extracting(CommitmentRule::getRule).containsExactly(RULE_NAME);
    }

    @Test
    @WithMockUser(roles = "po")
    void defineRule_nonExistingProject_returns404AndSavesNothing() throws Exception {
        long rulesBefore = ruleRepository.count();

        expectApiError(mvc.perform(post(BASE_URL + "/project/{projectID}/rule", NON_EXISTING_ID).param("rule", RULE_NAME)),
                NOT_FOUND, PROJECT_DOES_NOT_EXISTS, BASE_URL + "/project/" + NON_EXISTING_ID + "/rule");

        assertThat(ruleRepository.count()).isEqualTo(rulesBefore);
    }

    @Test
    @WithMockUser(roles = "po")
    void defineRule_withoutRuleParameter_returns400() throws Exception {
        expectApiError(mvc.perform(post(BASE_URL + "/project/{projectID}/rule", project.getId())),
                BAD_REQUEST, containsString("'rule'"), BASE_URL + "/project/" + project.getId() + "/rule");

        data.flushAndClear();
        assertThat(reloadProject().getDod()).isEmpty();
    }

    // --- PATCH /rule/{ruleID}?rule= ---

    @Test
    @WithMockUser(roles = "po")
    void updateRule_returns200AndStoresNewText() throws Exception {
        CommitmentRule rule = data.rule(project, RULE_NAME);

        mvc.perform(patch(BASE_URL + "/rule/{ruleID}", rule.getId()).param("rule", UPDATED_RULE_NAME))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ruleID", is(rule.getId())))
                .andExpect(jsonPath("$.ruleName", is(UPDATED_RULE_NAME)));

        data.flushAndClear();
        assertThat(ruleRepository.findById(rule.getId()).orElseThrow().getRule()).isEqualTo(UPDATED_RULE_NAME);
    }

    @Test
    @WithMockUser(roles = "po")
    void updateRule_nonExistingRule_returns404() throws Exception {
        expectApiError(mvc.perform(patch(BASE_URL + "/rule/{ruleID}", NON_EXISTING_ID).param("rule", UPDATED_RULE_NAME)),
                NOT_FOUND, COMMITMENT_RULE_DOES_NOT_EXISTS, BASE_URL + "/rule/" + NON_EXISTING_ID);
    }

    // --- DELETE /project/{projectID}/rule/{ruleID} ---

    @Test
    @WithMockUser(roles = "po")
    void deleteRule_returns200AndDeletesOnlyThatRule() throws Exception {
        CommitmentRule deleted = data.rule(project, RULE_NAME);
        CommitmentRule kept = data.rule(project, ANOTHER_RULE_NAME);

        mvc.perform(delete(BASE_URL + "/project/{projectID}/rule/{ruleID}", project.getId(), deleted.getId()))
                .andExpect(status().isOk());

        data.flushAndClear();
        assertThat(ruleRepository.findById(deleted.getId())).isEmpty();
        assertThat(reloadProject().getDod()).extracting(CommitmentRule::getId).containsExactly(kept.getId());
    }

    @Test
    @WithMockUser(roles = "po")
    void deleteRule_nonExistingProject_returns404() throws Exception {
        CommitmentRule rule = data.rule(project, RULE_NAME);

        expectApiError(mvc.perform(delete(BASE_URL + "/project/{projectID}/rule/{ruleID}", NON_EXISTING_ID, rule.getId())),
                NOT_FOUND, PROJECT_DOES_NOT_EXISTS, BASE_URL + "/project/" + NON_EXISTING_ID + "/rule/" + rule.getId());

        data.flushAndClear();
        assertThat(ruleRepository.findById(rule.getId())).isPresent();
    }

    @Test
    @WithMockUser(roles = "po")
    void deleteRule_nonExistingRule_returns404() throws Exception {
        expectApiError(mvc.perform(delete(BASE_URL + "/project/{projectID}/rule/{ruleID}", project.getId(), NON_EXISTING_ID)),
                NOT_FOUND, COMMITMENT_RULE_DOES_NOT_EXISTS,
                BASE_URL + "/project/" + project.getId() + "/rule/" + NON_EXISTING_ID);
    }

    /**
     * BUG (candidate issue): a rule of another project is not rejected. The service tries to delete it, which fails
     * only when written, on the foreign key from the other project's Definition of Done: in production 500 at commit.
     * Expected: 404 (the rule does not belong to the project) and nothing deleted. The persistence context is cleared
     * before the request, as in a real request; the rolled-back test transaction is flushed explicitly.
     */
    @Test
    @WithMockUser(roles = "po")
    void deleteRule_ruleOfAnotherProject_currentlyPassesTheServiceAndFailsOnlyWhenWritten() throws Exception {
        CommitmentRule ruleOfAnotherProject = data.rule(data.project(), RULE_NAME);
        data.flushAndClear();

        mvc.perform(delete(BASE_URL + "/project/{projectID}/rule/{ruleID}", project.getId(), ruleOfAnotherProject.getId()))
                .andExpect(status().isOk());

        assertThatThrownBy(data::flush).isInstanceOf(PersistenceException.class);
    }

    // --- DELETE /project/{projectID}/rule ---

    @Test
    @WithMockUser(roles = "po")
    void deleteAllRules_returns200AndDeletesRulesOfProjectOnly() throws Exception {
        CommitmentRule first = data.rule(project, RULE_NAME);
        CommitmentRule second = data.rule(project, ANOTHER_RULE_NAME);
        CommitmentRule ofAnotherProject = data.rule(data.project(), UPDATED_RULE_NAME);

        mvc.perform(delete(BASE_URL + "/project/{projectID}/rule", project.getId()))
                .andExpect(status().isOk());

        data.flushAndClear();
        assertThat(reloadProject().getDod()).isEmpty();
        assertThat(ruleRepository.findById(first.getId())).isEmpty();
        assertThat(ruleRepository.findById(second.getId())).isEmpty();
        assertThat(ruleRepository.findById(ofAnotherProject.getId())).isPresent();
    }

    @Test
    @WithMockUser(roles = "po")
    void deleteAllRules_nonExistingProject_returns404() throws Exception {
        expectApiError(mvc.perform(delete(BASE_URL + "/project/{projectID}/rule", NON_EXISTING_ID)),
                NOT_FOUND, PROJECT_DOES_NOT_EXISTS, BASE_URL + "/project/" + NON_EXISTING_ID + "/rule");
    }

    private Project reloadProject() {
        return projectRepository.findById(project.getId()).orElseThrow();
    }
}
