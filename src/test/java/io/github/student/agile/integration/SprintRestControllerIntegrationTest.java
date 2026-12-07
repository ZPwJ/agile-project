package io.github.student.agile.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayway.jsonpath.JsonPath;
import io.github.student.agile.config.TestConfiguration;
import io.github.student.agile.integration.support.IntegrationTestData;
import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.domain.SprintIssueEvent;
import io.github.student.agile.resource.dto.SprintDTO;
import io.github.student.agile.resource.repository.IssueRepository;
import io.github.student.agile.resource.repository.SprintIssueEventRepository;
import io.github.student.agile.resource.repository.SprintRepository;
import io.github.student.agile.resource.service.UserService;
import jakarta.transaction.Transactional;
import jakarta.validation.ConstraintViolationException;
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
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

import java.time.Instant;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;

import static io.github.student.agile.builder.SprintBuilder.SPRINT_GOAL;
import static io.github.student.agile.builder.UserBuilder.createCurrentLoggedInUser;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.ACTIVE_SPRINT_EXISTS;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.DONE_ISSUE_CANNOT_BE_ADDED_TO_SPRINT;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.EMPTY_SPRINT;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.ISSUE_ALREADY_HAS_SPRINT;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.ISSUE_DOES_NOT_EXISTS;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.ISSUE_NOT_IN_SPRINT;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.ISSUE_OF_ANOTHER_PROJECT;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.NO_ACTIVE_SPRINT_IN_PROJECT;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.NULL_IDENTIFIER;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.PROJECT_DOES_NOT_EXISTS;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.SPRINT_DOES_NOT_EXISTS;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.SPRINT_NAME_NOT_UNIQUE;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.SPRINT_START_DATE_IN_THE_FUTURE;
import static io.github.student.agile.integration.support.ApiErrorExpectations.expectApiError;
import static io.github.student.agile.integration.support.IntegrationTestData.PAST_START;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.DONE;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.IN_PROGRESS;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.TO_DO;
import static io.github.student.agile.resource.domain.dictionary.SprintEventType.SCOPE_AT_START;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.Mockito.when;
import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.NOT_FOUND;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * {@code /api/sprint} end to end: response, error format and the stored state.
 *
 * <p>Operations on a finished sprint are covered by {@link FinishedSprintIntegrationTest}.
 * Roles in {@code @WithMockUser} are informative only: security is not loaded in this context, so 401/403
 * from missing roles cannot be tested here (docs/sprint-analytics.md, 8.5).</p>
 */
@Transactional
@EnableJpaAuditing
@AutoConfigureMockMvc
@AutoConfigureTestDatabase
@Import(IntegrationTestData.class)
@EnableAutoConfiguration(exclude = SecurityAutoConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, classes = {TestConfiguration.class})
class SprintRestControllerIntegrationTest {

    private static final String BASE_URL = "/api/sprint";
    private static final Integer NON_EXISTING_ID = 999_999;
    private static final String SPRINT_1 = "Sprint 1";
    private static final String SPRINT_2 = "Sprint 2";
    private static final String SPRINT_3 = "Sprint 3";
    private static final String NEW_GOAL = "New sprint goal";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private IntegrationTestData data;

    @Autowired
    private SprintRepository sprintRepository;

    @Autowired
    private IssueRepository issueRepository;

    @Autowired
    private SprintIssueEventRepository eventRepository;

    @MockBean
    private UserService userService;

    private Project project;

    @BeforeEach
    void setUp() {
        when(userService.getCurrentLoggedUser()).thenReturn(createCurrentLoggedInUser());
        project = data.project();
    }

    // --- GET /api/sprint/active/{projectID} ---

    @Test
    @WithMockUser(roles = "dev")
    void getActiveSprint_returns200WithActiveSprintOfProject() throws Exception {
        data.plannedSprint(project, SPRINT_2);
        Sprint active = data.activeSprint(project, SPRINT_1);

        mvc.perform(get(BASE_URL + "/active/{projectID}", project.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is(active.getId())))
                .andExpect(jsonPath("$.name", is(SPRINT_1)))
                .andExpect(jsonPath("$.active", is(true)))
                .andExpect(jsonPath("$.projectID", is(project.getId())))
                .andExpect(jsonPath("$.startedAt", notNullValue()))
                .andExpect(jsonPath("$.endDate", nullValue()));
    }

    /** Current behaviour: no active sprint is not an error, the response is 200 without a body. */
    @Test
    @WithMockUser(roles = "dev")
    void getActiveSprint_noActiveSprint_returns200WithEmptyBody() throws Exception {
        data.plannedSprint(project, SPRINT_1);

        mvc.perform(get(BASE_URL + "/active/{projectID}", project.getId()))
                .andExpect(status().isOk())
                .andExpect(content().string(""));
    }

    @Test
    @WithMockUser(roles = "dev")
    void getActiveSprint_nonExistingProject_returns404() throws Exception {
        expectApiError(mvc.perform(get(BASE_URL + "/active/{projectID}", NON_EXISTING_ID)),
                NOT_FOUND, PROJECT_DOES_NOT_EXISTS, BASE_URL + "/active/" + NON_EXISTING_ID);
    }

    // --- GET /api/sprint/non-activated/{projectID} ---

    @Test
    @WithMockUser(roles = "dev")
    void getNonActivatedSprints_returns200WithPlannedSprintsOfProjectOnly() throws Exception {
        data.finishedSprint(project, SPRINT_1);
        data.activeSprint(project, SPRINT_2);
        Sprint planned = data.plannedSprint(project, SPRINT_3);
        data.plannedSprint(data.project(), SPRINT_3);

        mvc.perform(get(BASE_URL + "/non-activated/{projectID}", project.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id", is(planned.getId())))
                .andExpect(jsonPath("$[0].name", is(SPRINT_3)))
                .andExpect(jsonPath("$[0].active", is(false)));
    }

    @Test
    @WithMockUser(roles = "dev")
    void getNonActivatedSprints_nonExistingProject_returns404() throws Exception {
        expectApiError(mvc.perform(get(BASE_URL + "/non-activated/{projectID}", NON_EXISTING_ID)),
                NOT_FOUND, PROJECT_DOES_NOT_EXISTS, BASE_URL + "/non-activated/" + NON_EXISTING_ID);
    }

    // --- POST /api/sprint ---

    @Test
    @WithMockUser(roles = "sm")
    void createSprint_returns201AndStoresPlannedSprint() throws Exception {
        MvcResult result = postSprint(sprintRequest(null, SPRINT_1, project.getId()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id", notNullValue()))
                .andExpect(jsonPath("$.name", is(SPRINT_1)))
                .andExpect(jsonPath("$.sprintGoal", is(SPRINT_GOAL)))
                .andExpect(jsonPath("$.active", is(false)))
                .andExpect(jsonPath("$.projectID", is(project.getId())))
                .andExpect(jsonPath("$.startedAt", nullValue()))
                .andExpect(jsonPath("$.endDate", nullValue()))
                .andReturn();

        data.flushAndClear();
        Sprint stored = sprintRepository.findById(idOf(result)).orElseThrow();
        assertThat(stored.getName()).isEqualTo(SPRINT_1);
        assertThat(stored.getProject().getId()).isEqualTo(project.getId());
        assertThat(stored.getActive()).isFalse();
        assertThat(stored.getIsDone()).isFalse();
        assertThat(stored.getStartDate().toInstant()).isEqualTo(PAST_START.toInstant());
        assertThat(stored.getStartedAt()).isNull();
    }

    @Test
    @WithMockUser(roles = "sm")
    void createSprint_nonExistingProject_returns404() throws Exception {
        expectApiError(postSprint(sprintRequest(null, SPRINT_1, NON_EXISTING_ID)),
                NOT_FOUND, PROJECT_DOES_NOT_EXISTS, BASE_URL);

        assertThat(sprintRepository.findAll()).extracting(Sprint::getName).doesNotContain(SPRINT_1);
    }

    @Test
    @WithMockUser(roles = "sm")
    void createSprint_nameTakenInProject_returns409() throws Exception {
        data.plannedSprint(project, SPRINT_1);

        expectApiError(postSprint(sprintRequest(null, SPRINT_1, project.getId())),
                CONFLICT, SPRINT_NAME_NOT_UNIQUE, BASE_URL);

        assertThat(sprintRepository.findAll())
                .filteredOn(sprint -> sprint.getProject().getId().equals(project.getId()))
                .hasSize(1);
    }

    @Test
    @WithMockUser(roles = "sm")
    void createSprint_nameOfFinishedSprint_returns409() throws Exception {
        data.finishedSprint(project, SPRINT_1);

        expectApiError(postSprint(sprintRequest(null, SPRINT_1, project.getId())),
                CONFLICT, SPRINT_NAME_NOT_UNIQUE, BASE_URL);
    }

    @Test
    @WithMockUser(roles = "sm")
    void createSprint_withoutProjectID_returns400() throws Exception {
        expectApiError(postSprint(sprintRequest(null, SPRINT_1, null)),
                BAD_REQUEST, NULL_IDENTIFIER, BASE_URL);
    }

    /**
     * BUG (candidate issue): a sprint without a name is not validated by the service. The request passes and only
     * Hibernate rejects the row ({@code @NotNull Sprint.name}) when it is written. In production that happens
     * at commit, so the client gets 500 instead of 400; in this test the transaction is rolled back, so the
     * rejection is shown by flushing explicitly.
     */
    @Test
    @WithMockUser(roles = "sm")
    void createSprint_withoutName_currentlyPassesTheServiceAndFailsOnlyWhenWritten() throws Exception {
        postSprint(sprintRequest(null, null, project.getId()))
                .andExpect(status().isCreated());

        assertThatThrownBy(data::flush).isInstanceOf(ConstraintViolationException.class);
    }

    // --- PUT /api/sprint ---

    @Test
    @WithMockUser(roles = "sm")
    void updateSprint_returns200AndStoresChanges() throws Exception {
        Sprint sprint = data.plannedSprint(project, SPRINT_1);
        SprintDTO request = sprintRequest(sprint.getId(), SPRINT_2, project.getId());
        request.setSprintGoal(NEW_GOAL);

        putSprint(request)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is(sprint.getId())))
                .andExpect(jsonPath("$.name", is(SPRINT_2)))
                .andExpect(jsonPath("$.sprintGoal", is(NEW_GOAL)));

        data.flushAndClear();
        Sprint stored = sprintRepository.findById(sprint.getId()).orElseThrow();
        assertThat(stored.getName()).isEqualTo(SPRINT_2);
        assertThat(stored.getSprintGoal()).isEqualTo(NEW_GOAL);
    }

    @Test
    @WithMockUser(roles = "sm")
    void updateSprint_nonExistingSprint_returns404() throws Exception {
        expectApiError(putSprint(sprintRequest(NON_EXISTING_ID, SPRINT_1, project.getId())),
                NOT_FOUND, SPRINT_DOES_NOT_EXISTS, BASE_URL);
    }

    @Test
    @WithMockUser(roles = "sm")
    void updateSprint_nameTakenByAnotherSprint_returns409AndKeepsName() throws Exception {
        data.plannedSprint(project, SPRINT_1);
        Sprint sprint = data.plannedSprint(project, SPRINT_2);

        expectApiError(putSprint(sprintRequest(sprint.getId(), SPRINT_1, project.getId())),
                CONFLICT, SPRINT_NAME_NOT_UNIQUE, BASE_URL);

        data.flushAndClear();
        assertThat(sprintRepository.findById(sprint.getId()).orElseThrow().getName()).isEqualTo(SPRINT_2);
    }

    @Test
    @WithMockUser(roles = "sm")
    void updateSprint_withoutId_returns400() throws Exception {
        expectApiError(putSprint(sprintRequest(null, SPRINT_1, project.getId())),
                BAD_REQUEST, NULL_IDENTIFIER, BASE_URL);
    }

    @Test
    @WithMockUser(roles = "sm")
    void updateSprint_withoutProjectID_returns400() throws Exception {
        Sprint sprint = data.plannedSprint(project, SPRINT_1);

        expectApiError(putSprint(sprintRequest(sprint.getId(), SPRINT_2, null)),
                BAD_REQUEST, NULL_IDENTIFIER, BASE_URL);
    }

    // --- POST /api/sprint/{sprintID}/issue/{issueID} ---

    @Test
    @WithMockUser(roles = "dev")
    void addIssueToSprint_returns200AndAssignsIssue() throws Exception {
        Sprint sprint = data.plannedSprint(project, SPRINT_1);
        Issue issue = data.backlogIssue(project, TO_DO);

        mvc.perform(post(BASE_URL + "/{sprintID}/issue/{issueID}", sprint.getId(), issue.getId()))
                .andExpect(status().isOk());

        data.flushAndClear();
        assertThat(sprintOf(issue)).isEqualTo(sprint.getId());
        assertThat(issueRepository.findAllBySprint(sprintRepository.findById(sprint.getId()).orElseThrow()))
                .extracting(Issue::getId).containsExactly(issue.getId());
    }

    @Test
    @WithMockUser(roles = "dev")
    void addIssueToSprint_nonExistingIssue_returns404() throws Exception {
        Sprint sprint = data.plannedSprint(project, SPRINT_1);

        expectApiError(mvc.perform(post(BASE_URL + "/{sprintID}/issue/{issueID}", sprint.getId(), NON_EXISTING_ID)),
                NOT_FOUND, ISSUE_DOES_NOT_EXISTS, BASE_URL + "/" + sprint.getId() + "/issue/" + NON_EXISTING_ID);
    }

    @Test
    @WithMockUser(roles = "dev")
    void addIssueToSprint_nonExistingSprint_returns404AndLeavesIssueInBacklog() throws Exception {
        Issue issue = data.backlogIssue(project, TO_DO);

        expectApiError(mvc.perform(post(BASE_URL + "/{sprintID}/issue/{issueID}", NON_EXISTING_ID, issue.getId())),
                NOT_FOUND, SPRINT_DOES_NOT_EXISTS, BASE_URL + "/" + NON_EXISTING_ID + "/issue/" + issue.getId());

        data.flushAndClear();
        assertThat(sprintOf(issue)).isNull();
    }

    @Test
    @WithMockUser(roles = "dev")
    void addIssueToSprint_issueInAnotherSprint_returns409AndKeepsItThere() throws Exception {
        Sprint other = data.plannedSprint(project, SPRINT_1);
        Sprint sprint = data.plannedSprint(project, SPRINT_2);
        Issue issue = data.issueInSprint(other, TO_DO);

        expectApiError(mvc.perform(post(BASE_URL + "/{sprintID}/issue/{issueID}", sprint.getId(), issue.getId())),
                CONFLICT, ISSUE_ALREADY_HAS_SPRINT, BASE_URL + "/" + sprint.getId() + "/issue/" + issue.getId());

        data.flushAndClear();
        assertThat(sprintOf(issue)).isEqualTo(other.getId());
    }

    @Test
    @WithMockUser(roles = "dev")
    void addIssueToSprint_doneIssue_returns409AndLeavesIssueUnassigned() throws Exception {
        Sprint sprint = data.plannedSprint(project, SPRINT_1);
        Issue issue = data.backlogIssue(project, DONE);

        expectApiError(mvc.perform(post(BASE_URL + "/{sprintID}/issue/{issueID}", sprint.getId(), issue.getId())),
                CONFLICT, DONE_ISSUE_CANNOT_BE_ADDED_TO_SPRINT,
                BASE_URL + "/" + sprint.getId() + "/issue/" + issue.getId());

        data.flushAndClear();
        assertThat(sprintOf(issue)).isNull();
    }

    @Test
    @WithMockUser(roles = "dev")
    void addIssueToSprint_issueOfAnotherProject_returns409AndLeavesIssueUnassigned() throws Exception {
        Sprint sprint = data.plannedSprint(project, SPRINT_1);
        Issue issue = data.backlogIssue(data.project(), TO_DO);

        expectApiError(mvc.perform(post(BASE_URL + "/{sprintID}/issue/{issueID}", sprint.getId(), issue.getId())),
                CONFLICT, ISSUE_OF_ANOTHER_PROJECT,
                BASE_URL + "/" + sprint.getId() + "/issue/" + issue.getId());

        data.flushAndClear();
        assertThat(sprintOf(issue)).isNull();
    }

    // --- DELETE /api/sprint/{sprintID}/issue/delete/{issueID} ---

    @Test
    @WithMockUser(roles = "dev")
    void deleteIssueFromSprint_returns200AndUnassignsIssue() throws Exception {
        Sprint sprint = data.plannedSprint(project, SPRINT_1);
        Issue issue = data.issueInSprint(sprint, TO_DO);

        mvc.perform(delete(BASE_URL + "/{sprintID}/issue/delete/{issueID}", sprint.getId(), issue.getId()))
                .andExpect(status().isOk());

        data.flushAndClear();
        assertThat(sprintOf(issue)).isNull();
        assertThat(issueRepository.findById(issue.getId())).isPresent();
    }

    @Test
    @WithMockUser(roles = "dev")
    void deleteIssueFromSprint_nonExistingSprint_returns404() throws Exception {
        Issue issue = data.backlogIssue(project, TO_DO);

        expectApiError(mvc.perform(delete(BASE_URL + "/{sprintID}/issue/delete/{issueID}", NON_EXISTING_ID, issue.getId())),
                NOT_FOUND, SPRINT_DOES_NOT_EXISTS,
                BASE_URL + "/" + NON_EXISTING_ID + "/issue/delete/" + issue.getId());
    }

    @Test
    @WithMockUser(roles = "dev")
    void deleteIssueFromSprint_nonExistingIssue_returns404() throws Exception {
        Sprint sprint = data.plannedSprint(project, SPRINT_1);

        expectApiError(mvc.perform(delete(BASE_URL + "/{sprintID}/issue/delete/{issueID}", sprint.getId(), NON_EXISTING_ID)),
                NOT_FOUND, ISSUE_DOES_NOT_EXISTS,
                BASE_URL + "/" + sprint.getId() + "/issue/delete/" + NON_EXISTING_ID);
    }

    @Test
    @WithMockUser(roles = "dev")
    void deleteIssueFromSprint_issueOfAnotherSprint_returns404AndKeepsItThere() throws Exception {
        Sprint other = data.plannedSprint(project, SPRINT_1);
        Sprint sprint = data.plannedSprint(project, SPRINT_2);
        Issue issue = data.issueInSprint(other, TO_DO);

        expectApiError(mvc.perform(delete(BASE_URL + "/{sprintID}/issue/delete/{issueID}", sprint.getId(), issue.getId())),
                NOT_FOUND, ISSUE_NOT_IN_SPRINT,
                BASE_URL + "/" + sprint.getId() + "/issue/delete/" + issue.getId());

        data.flushAndClear();
        assertThat(sprintOf(issue)).isEqualTo(other.getId());
    }

    @Test
    @WithMockUser(roles = "dev")
    void deleteIssueFromSprint_backlogIssue_returns404() throws Exception {
        Sprint sprint = data.plannedSprint(project, SPRINT_1);
        Issue issue = data.backlogIssue(project, TO_DO);

        expectApiError(mvc.perform(delete(BASE_URL + "/{sprintID}/issue/delete/{issueID}", sprint.getId(), issue.getId())),
                NOT_FOUND, ISSUE_NOT_IN_SPRINT,
                BASE_URL + "/" + sprint.getId() + "/issue/delete/" + issue.getId());
    }

    // --- DELETE /api/sprint/{id} ---

    @Test
    @WithMockUser(roles = "sm")
    void deleteSprint_returns200_deletesSprintAndKeepsItsIssuesInBacklog() throws Exception {
        Sprint sprint = data.plannedSprint(project, SPRINT_1);
        Issue issue = data.issueInSprint(sprint, TO_DO);

        mvc.perform(delete(BASE_URL + "/{id}", sprint.getId()))
                .andExpect(status().isOk());

        data.flushAndClear();
        assertThat(sprintRepository.findById(sprint.getId())).isEmpty();
        assertThat(sprintOf(issue)).isNull();
    }

    @Test
    @WithMockUser(roles = "sm")
    void deleteSprint_nonExistingSprint_returns404() throws Exception {
        expectApiError(mvc.perform(delete(BASE_URL + "/{id}", NON_EXISTING_ID)),
                NOT_FOUND, SPRINT_DOES_NOT_EXISTS, BASE_URL + "/" + NON_EXISTING_ID);
    }

    // --- PATCH /api/sprint/start/{id} ---

    @Test
    @WithMockUser(roles = "sm")
    void startSprint_returns200_startsSprintAndRecordsScopeAtStart() throws Exception {
        Sprint sprint = data.plannedSprint(project, SPRINT_1);
        sprint.setStartDate(PAST_START);
        Issue first = data.issueInSprint(sprint, TO_DO);
        Issue second = data.issueInSprint(sprint, TO_DO);
        Instant before = Instant.now().truncatedTo(ChronoUnit.SECONDS);

        mvc.perform(patch(BASE_URL + "/start/{id}", sprint.getId()))
                .andExpect(status().isOk());

        Instant after = Instant.now().plusSeconds(1);
        data.flushAndClear();
        Sprint stored = sprintRepository.findById(sprint.getId()).orElseThrow();
        assertThat(stored.getActive()).isTrue();
        assertThat(stored.getIsDone()).isFalse();
        assertThat(stored.getStartedAt().toInstant()).isBetween(before, after);
        assertThat(stored.getStartDate().toInstant()).as("planned start is kept").isEqualTo(PAST_START.toInstant());
        assertThat(eventRepository.findAllBySprintIdOrderByOccurredAtAscIdAsc(sprint.getId()))
                .allSatisfy(event -> assertThat(event.getEventType()).isEqualTo(SCOPE_AT_START))
                .extracting(SprintIssueEvent::getIssueId)
                .containsExactlyInAnyOrder(first.getId(), second.getId());
    }

    @Test
    @WithMockUser(roles = "sm")
    void startSprint_withoutPlannedStartDate_setsItToTheActualStart() throws Exception {
        Sprint sprint = data.plannedSprint(project, SPRINT_1);
        sprint.setStartDate(null);
        data.issueInSprint(sprint, TO_DO);

        mvc.perform(patch(BASE_URL + "/start/{id}", sprint.getId()))
                .andExpect(status().isOk());

        data.flushAndClear();
        Sprint stored = sprintRepository.findById(sprint.getId()).orElseThrow();
        assertThat(stored.getStartDate().toInstant()).isEqualTo(stored.getStartedAt().toInstant());
    }

    @Test
    @WithMockUser(roles = "sm")
    void startSprint_withoutIssues_returns409AndLeavesSprintPlanned() throws Exception {
        Sprint sprint = data.plannedSprint(project, SPRINT_1);

        expectApiError(mvc.perform(patch(BASE_URL + "/start/{id}", sprint.getId())),
                CONFLICT, EMPTY_SPRINT, BASE_URL + "/start/" + sprint.getId());

        data.flushAndClear();
        assertNotStarted(sprint);
    }

    @Test
    @WithMockUser(roles = "sm")
    void startSprint_anotherSprintActive_returns409AndLeavesSprintPlanned() throws Exception {
        data.activeSprint(project, SPRINT_1);
        Sprint sprint = data.plannedSprint(project, SPRINT_2);
        data.issueInSprint(sprint, TO_DO);

        expectApiError(mvc.perform(patch(BASE_URL + "/start/{id}", sprint.getId())),
                CONFLICT, ACTIVE_SPRINT_EXISTS, BASE_URL + "/start/" + sprint.getId());

        data.flushAndClear();
        assertNotStarted(sprint);
    }

    @Test
    @WithMockUser(roles = "sm")
    void startSprint_plannedStartInTheFuture_returns409AndLeavesSprintPlanned() throws Exception {
        Sprint sprint = data.plannedSprint(project, SPRINT_1);
        sprint.setStartDate(ZonedDateTime.now().plusDays(2));
        data.issueInSprint(sprint, TO_DO);

        expectApiError(mvc.perform(patch(BASE_URL + "/start/{id}", sprint.getId())),
                CONFLICT, SPRINT_START_DATE_IN_THE_FUTURE, BASE_URL + "/start/" + sprint.getId());

        data.flushAndClear();
        assertNotStarted(sprint);
    }

    /**
     * Starting the sprint that is already active is rejected as "another active sprint": the sprint finds itself.
     * The more precise {@code SPRINT_ALREADY_STARTED} check in {@code SprintServiceImpl} is never reached.
     */
    @Test
    @WithMockUser(roles = "sm")
    void startSprint_alreadyActiveSprint_returns409() throws Exception {
        Sprint sprint = data.activeSprint(project, SPRINT_1);
        data.issueInSprint(sprint, TO_DO);

        expectApiError(mvc.perform(patch(BASE_URL + "/start/{id}", sprint.getId())),
                CONFLICT, ACTIVE_SPRINT_EXISTS, BASE_URL + "/start/" + sprint.getId());
    }

    // --- PATCH /api/sprint/project/{id}/stop ---

    @Test
    @WithMockUser(roles = "sm")
    void stopSprint_returns200_keepsFinishedSprintAndUnassignsIssues() throws Exception {
        Sprint sprint = data.activeSprint(project, SPRINT_1);
        Issue done = data.issueInSprint(sprint, DONE);
        Issue inProgress = data.issueInSprint(sprint, IN_PROGRESS);
        data.event(sprint, done, SCOPE_AT_START);
        data.event(sprint, inProgress, SCOPE_AT_START);
        Instant before = Instant.now().truncatedTo(ChronoUnit.SECONDS);

        mvc.perform(patch(BASE_URL + "/project/{id}/stop", project.getId()))
                .andExpect(status().isOk());

        Instant after = Instant.now().plusSeconds(1);
        data.flushAndClear();
        Sprint stored = sprintRepository.findById(sprint.getId()).orElseThrow();
        assertThat(stored.getActive()).isFalse();
        assertThat(stored.getIsDone()).isTrue();
        assertThat(stored.getEndDate().toInstant()).isBetween(before, after);
        assertThat(issueRepository.findAllBySprint(stored)).isEmpty();

        Issue storedDone = issueRepository.findById(done.getId()).orElseThrow();
        assertThat(storedDone.getSprint()).isNull();
        assertThat(storedDone.getIssueStatus().getId()).isEqualTo(DONE.getStatusID());
        Issue storedInProgress = issueRepository.findById(inProgress.getId()).orElseThrow();
        assertThat(storedInProgress.getSprint()).isNull();
        assertThat(storedInProgress.getIssueStatus().getId()).isEqualTo(TO_DO.getStatusID());

        assertThat(eventRepository.findAllBySprintIdOrderByOccurredAtAscIdAsc(sprint.getId()))
                .as("stopping records no REMOVED events")
                .extracting(SprintIssueEvent::getEventType)
                .containsOnly(SCOPE_AT_START);
    }

    @Test
    @WithMockUser(roles = "sm")
    void stopSprint_noActiveSprint_returns409() throws Exception {
        data.plannedSprint(project, SPRINT_1);

        expectApiError(mvc.perform(patch(BASE_URL + "/project/{id}/stop", project.getId())),
                CONFLICT, NO_ACTIVE_SPRINT_IN_PROJECT, BASE_URL + "/project/" + project.getId() + "/stop");
    }

    @Test
    @WithMockUser(roles = "sm")
    void stopSprint_nonExistingProject_returns404() throws Exception {
        expectApiError(mvc.perform(patch(BASE_URL + "/project/{id}/stop", NON_EXISTING_ID)),
                NOT_FOUND, PROJECT_DOES_NOT_EXISTS, BASE_URL + "/project/" + NON_EXISTING_ID + "/stop");
    }

    // --- helpers ---

    private ResultActions postSprint(SprintDTO body) throws Exception {
        return mvc.perform(post(BASE_URL)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body)));
    }

    private ResultActions putSprint(SprintDTO body) throws Exception {
        return mvc.perform(put(BASE_URL)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body)));
    }

    private static SprintDTO sprintRequest(Integer id, String name, Integer projectID) {
        return SprintDTO.builder()
                .id(id)
                .name(name)
                .sprintGoal(SPRINT_GOAL)
                .startTime(PAST_START)
                .projectID(projectID)
                .build();
    }

    private static Integer idOf(MvcResult result) throws Exception {
        return JsonPath.read(result.getResponse().getContentAsString(), "$.id");
    }

    private Integer sprintOf(Issue issue) {
        Sprint sprint = issueRepository.findById(issue.getId()).orElseThrow().getSprint();
        return sprint == null ? null : sprint.getId();
    }

    private void assertNotStarted(Sprint sprint) {
        Sprint stored = sprintRepository.findById(sprint.getId()).orElseThrow();
        assertThat(stored.getActive()).isFalse();
        assertThat(stored.getStartedAt()).isNull();
        assertThat(eventRepository.findAllBySprintIdOrderByOccurredAtAscIdAsc(sprint.getId())).isEmpty();
    }
}
