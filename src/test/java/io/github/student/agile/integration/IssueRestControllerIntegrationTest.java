package io.github.student.agile.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.student.agile.config.TestConfiguration;
import io.github.student.agile.integration.support.IntegrationTestData;
import io.github.student.agile.resource.domain.Backlog;
import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.domain.SprintIssueEvent;
import io.github.student.agile.resource.dto.request.IssueMRO;
import io.github.student.agile.resource.repository.IssueRepository;
import io.github.student.agile.resource.repository.ProjectRepository;
import io.github.student.agile.resource.repository.SprintIssueEventRepository;
import io.github.student.agile.resource.service.UserService;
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
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static io.github.student.agile.builder.CommentBuilder.DEFAULT_COMMENT_BODY;
import static io.github.student.agile.builder.IssueBuilder.OTHER_ISSUE_DESCRIPTION;
import static io.github.student.agile.builder.IssueBuilder.OTHER_ISSUE_NAME;
import static io.github.student.agile.builder.IssueBuilder.createDefaultIssue;
import static io.github.student.agile.builder.IssueBuilder.createIssueWithFakeIssuePriorityID;
import static io.github.student.agile.builder.IssueBuilder.createIssueWithFakeIssueTypeID;
import static io.github.student.agile.builder.UserBuilder.CURRENT_USER_UUID;
import static io.github.student.agile.builder.UserBuilder.SECOND_USER_UUID;
import static io.github.student.agile.builder.UserBuilder.createCurrentLoggedInUser;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.IMPOSSIBLE_ISSUE_STATUS_CHANGE_SPRINT_EMPTY;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.IMPOSSIBLE_ISSUE_STATUS_CHANGE_SPRINT_NOT_ACTIVE;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.ISSUE_DOES_NOT_EXISTS;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.ISSUE_ESTIMATION_NEGATIVE;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.ISSUE_NAME_EMPTY;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.ISSUE_PRIORITY_DOES_NOT_EXISTS;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.ISSUE_TYPE_DOES_NOT_EXISTS;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.NULL_IDENTIFIER;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.PROJECT_DOES_NOT_EXISTS;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.SPRINT_DOES_NOT_EXISTS;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.STATUS_DOES_NOT_EXISTS;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.STATUS_FLOW_ORDER_VIOLATION;
import static io.github.student.agile.integration.support.ApiErrorExpectations.expectApiError;
import static io.github.student.agile.resource.domain.dictionary.IssuePriorityID.CRITICAL;
import static io.github.student.agile.resource.domain.dictionary.IssuePriorityID.LOW;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.DONE;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.IN_PROGRESS;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.IN_TESTS;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.TO_DO;
import static io.github.student.agile.resource.domain.dictionary.IssueTypeID.BUG;
import static io.github.student.agile.resource.domain.dictionary.SprintEventType.COMPLETED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.everyItem;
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
 * {@code /api/issue} end to end: request validation, response and the stored state.
 *
 * <p>A non-existing issue in {@code GET /details/{id}} is covered by {@link ErrorResponseIntegrationTest}.
 * Security is not loaded in this context, so 401/403 from roles are not tested here.</p>
 */
@Transactional
@EnableJpaAuditing
@AutoConfigureMockMvc
@AutoConfigureTestDatabase
@Import(IntegrationTestData.class)
@EnableAutoConfiguration(exclude = SecurityAutoConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, classes = {TestConfiguration.class})
class IssueRestControllerIntegrationTest {

    private static final String ISSUE_CONTROLLER_BASE_URL = "/api/issue";
    private static final Integer STORED_ESTIMATION = 8;
    private static final Integer NON_EXISTING_ID = 999_999;
    private static final String NEGATIVE_ESTIMATION_MESSAGE = "estimation: " + ISSUE_ESTIMATION_NEGATIVE;

    @Autowired
    private MockMvc mvc;

    @MockBean
    private UserService userService;

    @Autowired
    private IntegrationTestData data;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private IssueRepository issueRepository;

    @Autowired
    private SprintIssueEventRepository eventRepository;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private Project project;

    @BeforeEach
    void setUp() {
        when(userService.getCurrentLoggedUser()).thenReturn(createCurrentLoggedInUser());
        when(userService.getUserSafely(CURRENT_USER_UUID)).thenReturn(createCurrentLoggedInUser());
        when(userService.getUserByUUID(CURRENT_USER_UUID)).thenReturn(createCurrentLoggedInUser());
        project = data.project();
    }

    // --- GET /api/issue?projectID= ---

    @Test
    @WithMockUser(roles = "dev")
    void getIssues_returns200WithBacklogIssuesOfProjectOnly() throws Exception {
        Issue toDo = data.backlogIssue(project, TO_DO);
        Issue done = data.backlogIssue(project, DONE);
        data.backlogIssue(data.project(), TO_DO);

        mvc.perform(get(ISSUE_CONTROLLER_BASE_URL).param("projectID", String.valueOf(project.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[*].id", containsInAnyOrder(toDo.getId(), done.getId())))
                .andExpect(jsonPath("$[*].projectID", everyItem(is(project.getId()))));
    }

    @Test
    @WithMockUser(roles = "dev")
    void getIssues_nonExistingProject_returns404() throws Exception {
        expectApiError(mvc.perform(get(ISSUE_CONTROLLER_BASE_URL).param("projectID", String.valueOf(NON_EXISTING_ID))),
                NOT_FOUND, PROJECT_DOES_NOT_EXISTS, ISSUE_CONTROLLER_BASE_URL);
    }

    @Test
    @WithMockUser(roles = "dev")
    void getIssues_withoutProjectID_returns400() throws Exception {
        expectApiError(mvc.perform(get(ISSUE_CONTROLLER_BASE_URL)),
                BAD_REQUEST, containsString("'projectID'"), ISSUE_CONTROLLER_BASE_URL);
    }

    // --- GET /api/issue/product-backlog?projectID= ---

    @Test
    @WithMockUser(roles = "po")
    void getProductBacklog_returns200WithToDoIssuesOutsideSprintsOnly() throws Exception {
        Issue planned = data.backlogIssue(project, TO_DO);
        data.backlogIssue(project, DONE);
        data.issueInSprint(data.plannedSprint(project, "Sprint 1"), TO_DO);

        mvc.perform(get(ISSUE_CONTROLLER_BASE_URL + "/product-backlog").param("projectID", String.valueOf(project.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id", is(planned.getId())))
                .andExpect(jsonPath("$[0].issueStatusID", is(TO_DO.getStatusID())))
                .andExpect(jsonPath("$[0].sprintID", nullValue()));
    }

    @Test
    @WithMockUser(roles = "po")
    void getProductBacklog_nonExistingProject_returns404() throws Exception {
        expectApiError(mvc.perform(get(ISSUE_CONTROLLER_BASE_URL + "/product-backlog")
                        .param("projectID", String.valueOf(NON_EXISTING_ID))),
                NOT_FOUND, PROJECT_DOES_NOT_EXISTS, ISSUE_CONTROLLER_BASE_URL + "/product-backlog");
    }

    // --- GET /api/issue/product-backlog-history?projectID= ---

    @Test
    @WithMockUser(roles = "po")
    void getProductBacklogHistory_returns200WithDoneIssuesOnly() throws Exception {
        Issue done = data.backlogIssue(project, DONE);
        data.backlogIssue(project, TO_DO);

        mvc.perform(get(ISSUE_CONTROLLER_BASE_URL + "/product-backlog-history")
                        .param("projectID", String.valueOf(project.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id", is(done.getId())))
                .andExpect(jsonPath("$[0].issueStatusID", is(DONE.getStatusID())));
    }

    @Test
    @WithMockUser(roles = "po")
    void getProductBacklogHistory_nonExistingProject_returns404() throws Exception {
        expectApiError(mvc.perform(get(ISSUE_CONTROLLER_BASE_URL + "/product-backlog-history")
                        .param("projectID", String.valueOf(NON_EXISTING_ID))),
                NOT_FOUND, PROJECT_DOES_NOT_EXISTS, ISSUE_CONTROLLER_BASE_URL + "/product-backlog-history");
    }

    // --- GET /api/issue/user-assigned ---

    /** Takes no input, so there is no error path to test. */
    @Test
    @WithMockUser(roles = "dev")
    void getAssignedIssues_returns200WithIssuesOfCurrentUserOnly() throws Exception {
        Issue mine = data.backlogIssue(project, IN_PROGRESS);
        mine.setAssigneeID(CURRENT_USER_UUID);
        data.backlogIssue(project, IN_PROGRESS).setAssigneeID(SECOND_USER_UUID);
        data.backlogIssue(project, TO_DO);

        mvc.perform(get(ISSUE_CONTROLLER_BASE_URL + "/user-assigned"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id", is(mine.getId())))
                .andExpect(jsonPath("$[0].assignee.uuid", is(CURRENT_USER_UUID)));
    }

    // --- GET /api/issue/sprint/{id} ---

    @Test
    @WithMockUser(roles = "dev")
    void getSprintIssues_returns200WithIssuesOfThatSprintOnly() throws Exception {
        Sprint sprint = data.plannedSprint(project, "Sprint 1");
        Issue first = data.issueInSprint(sprint, TO_DO);
        Issue second = data.issueInSprint(sprint, TO_DO);
        data.issueInSprint(data.plannedSprint(project, "Sprint 2"), TO_DO);
        data.backlogIssue(project, TO_DO);

        mvc.perform(get(ISSUE_CONTROLLER_BASE_URL + "/sprint/{id}", sprint.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[*].id", containsInAnyOrder(first.getId(), second.getId())))
                .andExpect(jsonPath("$[*].sprintID", everyItem(is(sprint.getId()))));
    }

    @Test
    @WithMockUser(roles = "dev")
    void getSprintIssues_nonExistingSprint_returns404() throws Exception {
        expectApiError(mvc.perform(get(ISSUE_CONTROLLER_BASE_URL + "/sprint/{id}", NON_EXISTING_ID)),
                NOT_FOUND, SPRINT_DOES_NOT_EXISTS, ISSUE_CONTROLLER_BASE_URL + "/sprint/" + NON_EXISTING_ID);
    }

    // --- GET /api/issue/details/{id} ---

    @Test
    @WithMockUser(roles = "dev")
    void getIssueDetails_returns200WithIssueAndItsComments() throws Exception {
        Issue issue = data.backlogIssue(project, TO_DO);
        data.comment(issue, DEFAULT_COMMENT_BODY, CURRENT_USER_UUID);

        mvc.perform(get(ISSUE_CONTROLLER_BASE_URL + "/details/{id}", issue.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.issueID", is(issue.getId())))
                .andExpect(jsonPath("$.name", is(issue.getName())))
                .andExpect(jsonPath("$.description", is(issue.getDescription())))
                .andExpect(jsonPath("$.estimation", is(issue.getEstimation())))
                .andExpect(jsonPath("$.issueStatusID", is(TO_DO.getStatusID())))
                .andExpect(jsonPath("$.projectID", is(project.getId())))
                .andExpect(jsonPath("$.sprintID", nullValue()))
                .andExpect(jsonPath("$.comments", hasSize(1)))
                .andExpect(jsonPath("$.comments[0].body", is(DEFAULT_COMMENT_BODY)))
                .andExpect(jsonPath("$.comments[0].author.uuid", is(CURRENT_USER_UUID)));
    }

    // --- POST /api/issue ---

    @Test
    @WithMockUser(roles = "po")
    void createIssue_returns201WithDefaultsAndAddsIssueToBacklog() throws Exception {
        postIssue(createDefaultIssue(project.getId()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.issueID", notNullValue()))
                .andExpect(jsonPath("$.issueStatusID", is(TO_DO.getStatusID())))
                .andExpect(jsonPath("$.issueTypeID", is(BUG.getTypeID())))
                .andExpect(jsonPath("$.issuePriorityID", is(CRITICAL.getPriorityID())))
                .andExpect(jsonPath("$.projectID", is(project.getId())))
                .andExpect(jsonPath("$.reporter.uuid", is(CURRENT_USER_UUID)))
                .andExpect(jsonPath("$.sprintID", nullValue()));

        data.flushAndClear();
        assertThat(reloadBacklog().getIssues()).hasSize(1);
        Issue stored = reloadBacklog().getIssues().iterator().next();
        assertThat(stored.getReporterID()).isEqualTo(CURRENT_USER_UUID);
        assertThat(stored.getIssueStatus().getId()).isEqualTo(TO_DO.getStatusID());
        assertThat(stored.getSprint()).isNull();
    }

    @Test
    @WithMockUser(roles = "po")
    void createIssue_nonExistingProject_returns404AndSavesNothing() throws Exception {
        long issuesBefore = issueRepository.count();

        expectApiError(postIssue(createDefaultIssue(NON_EXISTING_ID)),
                NOT_FOUND, PROJECT_DOES_NOT_EXISTS, ISSUE_CONTROLLER_BASE_URL);

        assertThat(issueRepository.count()).isEqualTo(issuesBefore);
    }

    @Test
    @WithMockUser(roles = "po")
    void createIssue_withoutProjectID_returns400AndSavesNothing() throws Exception {
        long issuesBefore = issueRepository.count();

        expectApiError(postIssue(createDefaultIssue(null)),
                BAD_REQUEST, NULL_IDENTIFIER, ISSUE_CONTROLLER_BASE_URL);

        assertThat(issueRepository.count()).isEqualTo(issuesBefore);
    }

    @Test
    @WithMockUser(roles = "po")
    void createIssue_nonExistingType_returns404AndSavesNothing() throws Exception {
        expectApiError(postIssue(createIssueWithFakeIssueTypeID(project.getId())),
                NOT_FOUND, ISSUE_TYPE_DOES_NOT_EXISTS, ISSUE_CONTROLLER_BASE_URL);

        assertThat(reloadBacklog().getIssues()).isEmpty();
    }

    @Test
    @WithMockUser(roles = "po")
    void createIssue_nonExistingPriority_returns404AndSavesNothing() throws Exception {
        expectApiError(postIssue(createIssueWithFakeIssuePriorityID(project.getId())),
                NOT_FOUND, ISSUE_PRIORITY_DOES_NOT_EXISTS, ISSUE_CONTROLLER_BASE_URL);

        assertThat(reloadBacklog().getIssues()).isEmpty();
    }

    @Test
    @WithMockUser
    void createIssue_negativeEstimation_returns400AndSavesNothing() throws Exception {
        long issuesBefore = issueRepository.count();

        postIssue(createRequest(-1))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.timestamp", notNullValue()))
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.error", is("Bad Request")))
                .andExpect(jsonPath("$.message", is(NEGATIVE_ESTIMATION_MESSAGE)))
                .andExpect(jsonPath("$.path", is(ISSUE_CONTROLLER_BASE_URL)));

        assertThat(issueRepository.count()).isEqualTo(issuesBefore);
        assertThat(reloadBacklog().getIssues()).isEmpty();
    }

    @Test
    @WithMockUser
    void createIssue_zeroEstimation_returns201AndSavesIssue() throws Exception {
        postIssue(createRequest(0))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.issueID", notNullValue()))
                .andExpect(jsonPath("$.estimation", is(0)));

        assertThat(reloadBacklog().getIssues()).singleElement()
                .extracting(Issue::getEstimation).isEqualTo(0);
    }

    @Test
    @WithMockUser
    void createIssue_withoutEstimation_returns201AndSavesIssue() throws Exception {
        postIssue(createRequest(null))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.issueID", notNullValue()))
                .andExpect(jsonPath("$.estimation", nullValue()));

        assertThat(reloadBacklog().getIssues()).singleElement()
                .extracting(Issue::getEstimation).isNull();
    }

    // --- PUT /api/issue ---

    @Test
    @WithMockUser(roles = "dev")
    void updateIssue_returns200AndStoresChanges() throws Exception {
        Issue issue = createIssue(STORED_ESTIMATION);
        IssueMRO request = updateRequest(issue, 5);
        request.setIssuePriorityID(LOW.getPriorityID());

        putIssue(request)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.issueID", is(issue.getId())))
                .andExpect(jsonPath("$.name", is(OTHER_ISSUE_NAME)))
                .andExpect(jsonPath("$.description", is(OTHER_ISSUE_DESCRIPTION)))
                .andExpect(jsonPath("$.issuePriorityID", is(LOW.getPriorityID())));

        data.flushAndClear();
        Issue stored = reload(issue);
        assertThat(stored.getName()).isEqualTo(OTHER_ISSUE_NAME);
        assertThat(stored.getDescription()).isEqualTo(OTHER_ISSUE_DESCRIPTION);
        assertThat(stored.getEstimation()).isEqualTo(5);
        assertThat(stored.getIssuePriority().getId()).isEqualTo(LOW.getPriorityID());
    }

    @Test
    @WithMockUser(roles = "dev")
    void updateIssue_withoutIssueID_returns400() throws Exception {
        IssueMRO request = updateRequest(createIssue(STORED_ESTIMATION), 5);
        request.setIssueID(null);

        expectApiError(putIssue(request), BAD_REQUEST, NULL_IDENTIFIER, ISSUE_CONTROLLER_BASE_URL);
    }

    @Test
    @WithMockUser(roles = "dev")
    void updateIssue_withoutName_returns400AndLeavesIssueUnchanged() throws Exception {
        Issue issue = createIssue(STORED_ESTIMATION);
        String nameBefore = issue.getName();
        IssueMRO request = updateRequest(issue, 5);
        request.setName(null);

        expectApiError(putIssue(request), BAD_REQUEST, ISSUE_NAME_EMPTY, ISSUE_CONTROLLER_BASE_URL);

        assertThat(reload(issue).getName()).isEqualTo(nameBefore);
    }

    @Test
    @WithMockUser(roles = "dev")
    void updateIssue_nonExistingIssue_returns404() throws Exception {
        IssueMRO request = createRequest(STORED_ESTIMATION);
        request.setIssueID(NON_EXISTING_ID);

        expectApiError(putIssue(request), NOT_FOUND, ISSUE_DOES_NOT_EXISTS, ISSUE_CONTROLLER_BASE_URL);
    }

    @Test
    @WithMockUser
    void updateIssue_negativeEstimation_returns400AndLeavesIssueUnchanged() throws Exception {
        Issue issue = createIssue(STORED_ESTIMATION);
        String nameBefore = issue.getName();
        String descriptionBefore = issue.getDescription();

        putIssue(updateRequest(issue, -1))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.timestamp", notNullValue()))
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.error", is("Bad Request")))
                .andExpect(jsonPath("$.message", is(NEGATIVE_ESTIMATION_MESSAGE)))
                .andExpect(jsonPath("$.path", is(ISSUE_CONTROLLER_BASE_URL)));

        Issue stored = reload(issue);
        assertThat(stored.getEstimation()).isEqualTo(STORED_ESTIMATION);
        assertThat(stored.getName()).isEqualTo(nameBefore);
        assertThat(stored.getDescription()).isEqualTo(descriptionBefore);
    }

    @Test
    @WithMockUser
    void updateIssue_zeroEstimation_returns200AndUpdatesIssue() throws Exception {
        Issue issue = createIssue(STORED_ESTIMATION);

        putIssue(updateRequest(issue, 0))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.issueID", is(issue.getId())))
                .andExpect(jsonPath("$.estimation", is(0)));

        assertThat(reload(issue).getEstimation()).isEqualTo(0);
    }

    @Test
    @WithMockUser
    void updateIssue_withoutEstimation_returns200AndClearsEstimation() throws Exception {
        Issue issue = createIssue(STORED_ESTIMATION);

        putIssue(updateRequest(issue, null))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.issueID", is(issue.getId())))
                .andExpect(jsonPath("$.estimation", nullValue()));

        assertThat(reload(issue).getEstimation()).isNull();
    }

    // --- DELETE /api/issue/{id} ---

    @Test
    @WithMockUser(roles = "po")
    void deleteIssue_returns200AndRemovesIssueFromBacklog() throws Exception {
        Issue deleted = data.backlogIssue(project, TO_DO);
        Issue kept = data.backlogIssue(project, TO_DO);

        mvc.perform(delete(ISSUE_CONTROLLER_BASE_URL + "/{id}", deleted.getId()))
                .andExpect(status().isOk());

        data.flushAndClear();
        assertThat(issueRepository.findById(deleted.getId())).isEmpty();
        assertThat(reloadBacklog().getIssues()).extracting(Issue::getId).containsExactly(kept.getId());
    }

    @Test
    @WithMockUser(roles = "po")
    void deleteIssue_nonExistingIssue_returns404() throws Exception {
        expectApiError(mvc.perform(delete(ISSUE_CONTROLLER_BASE_URL + "/{id}", NON_EXISTING_ID)),
                NOT_FOUND, ISSUE_DOES_NOT_EXISTS, ISSUE_CONTROLLER_BASE_URL + "/" + NON_EXISTING_ID);
    }

    // --- POST /api/issue/{id}/assign, PUT /api/issue/{id}/delete-assignment ---

    @Test
    @WithMockUser(roles = "dev")
    void assignCurrentUser_returns200AndStoresAssignee() throws Exception {
        Issue issue = data.backlogIssue(project, TO_DO);

        mvc.perform(post(ISSUE_CONTROLLER_BASE_URL + "/{id}/assign", issue.getId()))
                .andExpect(status().isOk());

        data.flushAndClear();
        assertThat(reload(issue).getAssigneeID()).isEqualTo(CURRENT_USER_UUID);
    }

    @Test
    @WithMockUser(roles = "dev")
    void assignCurrentUser_nonExistingIssue_returns404() throws Exception {
        expectApiError(mvc.perform(post(ISSUE_CONTROLLER_BASE_URL + "/{id}/assign", NON_EXISTING_ID)),
                NOT_FOUND, ISSUE_DOES_NOT_EXISTS, ISSUE_CONTROLLER_BASE_URL + "/" + NON_EXISTING_ID + "/assign");
    }

    @Test
    @WithMockUser(roles = "dev")
    void deleteAssignment_returns200AndClearsAssignee() throws Exception {
        Issue issue = data.backlogIssue(project, IN_PROGRESS);
        issue.setAssigneeID(CURRENT_USER_UUID);

        mvc.perform(put(ISSUE_CONTROLLER_BASE_URL + "/{id}/delete-assignment", issue.getId()))
                .andExpect(status().isOk());

        data.flushAndClear();
        assertThat(reload(issue).getAssigneeID()).isNull();
    }

    @Test
    @WithMockUser(roles = "dev")
    void deleteAssignment_nonExistingIssue_returns404() throws Exception {
        expectApiError(mvc.perform(put(ISSUE_CONTROLLER_BASE_URL + "/{id}/delete-assignment", NON_EXISTING_ID)),
                NOT_FOUND, ISSUE_DOES_NOT_EXISTS,
                ISSUE_CONTROLLER_BASE_URL + "/" + NON_EXISTING_ID + "/delete-assignment");
    }

    // --- PATCH /api/issue/{id}/status/{statusID} ---

    @Test
    @WithMockUser(roles = "dev")
    void changeStatus_nextStatusInActiveSprint_returns200AndStoresStatus() throws Exception {
        Issue issue = data.issueInSprint(data.activeSprint(project, "Sprint 1"), TO_DO);

        changeStatus(issue.getId(), IN_PROGRESS.getStatusID())
                .andExpect(status().isOk());

        data.flushAndClear();
        assertThat(reload(issue).getIssueStatus().getId()).isEqualTo(IN_PROGRESS.getStatusID());
    }

    @Test
    @WithMockUser(roles = "dev")
    void changeStatus_toDoneInActiveSprint_returns200AndRecordsCompletion() throws Exception {
        Sprint sprint = data.activeSprint(project, "Sprint 1");
        Issue issue = data.issueInSprint(sprint, IN_TESTS);

        changeStatus(issue.getId(), DONE.getStatusID())
                .andExpect(status().isOk());

        data.flushAndClear();
        assertThat(reload(issue).getIssueStatus().getId()).isEqualTo(DONE.getStatusID());
        assertThat(eventRepository.findAllBySprintIdOrderByOccurredAtAscIdAsc(sprint.getId()))
                .extracting(SprintIssueEvent::getEventType, SprintIssueEvent::getIssueId)
                .containsExactly(tuple(COMPLETED, issue.getId()));
    }

    @Test
    @WithMockUser(roles = "dev")
    void changeStatus_issueOutsideSprint_returns409AndKeepsStatus() throws Exception {
        Issue issue = data.backlogIssue(project, TO_DO);

        expectApiError(changeStatus(issue.getId(), IN_PROGRESS.getStatusID()),
                CONFLICT, IMPOSSIBLE_ISSUE_STATUS_CHANGE_SPRINT_EMPTY, statusUrl(issue.getId(), IN_PROGRESS.getStatusID()));

        assertThat(reload(issue).getIssueStatus().getId()).isEqualTo(TO_DO.getStatusID());
    }

    @Test
    @WithMockUser(roles = "dev")
    void changeStatus_issueInNotStartedSprint_returns409() throws Exception {
        Issue issue = data.issueInSprint(data.plannedSprint(project, "Sprint 1"), TO_DO);

        expectApiError(changeStatus(issue.getId(), IN_PROGRESS.getStatusID()),
                CONFLICT, IMPOSSIBLE_ISSUE_STATUS_CHANGE_SPRINT_NOT_ACTIVE,
                statusUrl(issue.getId(), IN_PROGRESS.getStatusID()));
    }

    @Test
    @WithMockUser(roles = "dev")
    void changeStatus_skippingStatuses_returns409AndKeepsStatus() throws Exception {
        Issue issue = data.issueInSprint(data.activeSprint(project, "Sprint 1"), TO_DO);

        expectApiError(changeStatus(issue.getId(), DONE.getStatusID()),
                CONFLICT, STATUS_FLOW_ORDER_VIOLATION, statusUrl(issue.getId(), DONE.getStatusID()));

        data.flushAndClear();
        assertThat(reload(issue).getIssueStatus().getId()).isEqualTo(TO_DO.getStatusID());
    }

    @Test
    @WithMockUser(roles = "dev")
    void changeStatus_nonExistingStatus_returns404() throws Exception {
        Issue issue = data.issueInSprint(data.activeSprint(project, "Sprint 1"), TO_DO);

        expectApiError(changeStatus(issue.getId(), NON_EXISTING_ID),
                NOT_FOUND, STATUS_DOES_NOT_EXISTS, statusUrl(issue.getId(), NON_EXISTING_ID));
    }

    @Test
    @WithMockUser(roles = "dev")
    void changeStatus_nonExistingIssue_returns404() throws Exception {
        expectApiError(changeStatus(NON_EXISTING_ID, IN_PROGRESS.getStatusID()),
                NOT_FOUND, ISSUE_DOES_NOT_EXISTS, statusUrl(NON_EXISTING_ID, IN_PROGRESS.getStatusID()));
    }

    // --- requests ---

    private ResultActions postIssue(IssueMRO body) throws Exception {
        return mvc.perform(post(ISSUE_CONTROLLER_BASE_URL)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body)));
    }

    private ResultActions putIssue(IssueMRO body) throws Exception {
        return mvc.perform(put(ISSUE_CONTROLLER_BASE_URL)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body)));
    }

    private ResultActions changeStatus(Integer issueID, Integer statusID) throws Exception {
        return mvc.perform(patch(ISSUE_CONTROLLER_BASE_URL + "/{id}/status/{statusID}", issueID, statusID));
    }

    private static String statusUrl(Integer issueID, Integer statusID) {
        return ISSUE_CONTROLLER_BASE_URL + "/" + issueID + "/status/" + statusID;
    }

    /** Body of {@code POST /api/issue} for the test project. */
    private IssueMRO createRequest(Integer estimation) {
        IssueMRO request = createDefaultIssue(project.getId());
        request.setEstimation(estimation);
        return request;
    }

    /** Body of {@code PUT /api/issue}; name and description are required by {@code updateIssue}. */
    private IssueMRO updateRequest(Issue issue, Integer estimation) {
        IssueMRO request = createDefaultIssue(project.getId());
        request.setIssueID(issue.getId());
        request.setName(OTHER_ISSUE_NAME);
        request.setDescription(OTHER_ISSUE_DESCRIPTION);
        request.setEstimation(estimation);
        return request;
    }

    // --- test data ---

    /** Stores an issue in the backlog of the test project, as {@code createIssue} does. */
    private Issue createIssue(Integer estimation) {
        Issue issue = data.backlogIssue(project, TO_DO);
        issue.setEstimation(estimation);
        return issueRepository.save(issue);
    }

    private Issue reload(Issue issue) {
        return issueRepository.findById(issue.getId()).orElseThrow();
    }

    private Backlog reloadBacklog() {
        return projectRepository.findById(project.getId()).orElseThrow().getBacklog();
    }
}
