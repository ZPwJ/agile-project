package io.github.student.agile.integration;

import io.github.student.agile.config.TestConfiguration;
import io.github.student.agile.exception.handler.ApiExceptionHandler;
import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.repository.IssueRepository;
import io.github.student.agile.resource.repository.IssueStatusRepository;
import io.github.student.agile.resource.repository.ProjectRepository;
import io.github.student.agile.resource.repository.SprintIssueEventRepository;
import io.github.student.agile.resource.repository.SprintRepository;
import io.github.student.agile.resource.service.IssueService;
import io.github.student.agile.resource.service.SprintService;
import io.github.student.agile.resource.service.UserService;
import jakarta.transaction.Transactional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.security.servlet.SecurityAutoConfiguration;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static io.github.student.agile.builder.IssueBuilder.createIssueEntityWithIssueStatus;
import static io.github.student.agile.builder.ProjectBuilder.createProjectEntity;
import static io.github.student.agile.builder.SprintBuilder.createFinishedSprintEntity;
import static io.github.student.agile.builder.SprintBuilder.createSprintEntity;
import static io.github.student.agile.builder.SprintIssueEventBuilder.createSprintIssueEvent;
import static io.github.student.agile.builder.UserBuilder.createCurrentLoggedInUser;
import static io.github.student.agile.builder.UserBuilder.prepareAnotherUserMock;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.SPRINT_DOES_NOT_EXISTS;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.DONE;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.IN_TESTS;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.TO_DO;
import static io.github.student.agile.resource.domain.dictionary.SprintIssueEventType.ADDED;
import static io.github.student.agile.resource.domain.dictionary.SprintIssueEventType.SCOPE_AT_START;
import static java.lang.Boolean.FALSE;
import static java.lang.Boolean.TRUE;
import static org.hamcrest.Matchers.is;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Transactional
@AutoConfigureMockMvc
@AutoConfigureTestDatabase
@Import(ApiExceptionHandler.class)
@EnableAutoConfiguration(exclude = SecurityAutoConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, classes = {TestConfiguration.class})
class SprintReportRestControllerIntegrationTest {

    private static final String SPRINT_REPORT_URL = "/api/sprints/{id}/report";
    private static final int NOT_EXISTING_SPRINT_ID = -1;
    private static final int FIRST_ISSUE_ID = 101;
    private static final int SECOND_ISSUE_ID = 102;
    private static final int THIRD_ISSUE_ID = 103;

    @Autowired
    private MockMvc mvc;

    @MockBean
    private UserService userService;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private SprintRepository sprintRepository;

    @Autowired
    private IssueRepository issueRepository;

    @Autowired
    private IssueStatusRepository issueStatusRepository;

    @Autowired
    private SprintIssueEventRepository sprintIssueEventRepository;

    @Autowired
    private SprintService sprintService;

    @Autowired
    private IssueService issueService;

    @BeforeEach
    void setUp() {
        when(userService.getCurrentLoggedUser()).thenReturn(createCurrentLoggedInUser());
    }

    @Test
    @DisplayName("given sprint with done and unfinished issues, when requesting sprint report, then report with velocity is returned")
    void shouldReturnSprintReportWhenSprintExists() throws Exception {
        Sprint sprint = givenSprintWithDoneAndUnfinishedIssue();

        var response = mvc.perform(get(SPRINT_REPORT_URL, sprint.getId()));

        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.sprintId", is(sprint.getId())))
                .andExpect(jsonPath("$.projectId", is(sprint.getProject().getId())))
                .andExpect(jsonPath("$.completedIssues", is(1)))
                .andExpect(jsonPath("$.uncompletedIssues", is(1)))
                .andExpect(jsonPath("$.totalStoryPoints", is(26)))
                .andExpect(jsonPath("$.velocity", is(13)))
                .andExpect(jsonPath("$.uncompletedStoryPoints", is(13)));
    }

    @Test
    @DisplayName("given finished sprint with scope recorded at start, when requesting sprint report, then report contains start and end dates and initial issue count")
    void shouldReturnDatesAndInitialIssueCountWhenSprintWasStarted() throws Exception {
        Sprint sprint = givenFinishedSprintWithTwoIssuesInScopeAtStart();

        var response = mvc.perform(get(SPRINT_REPORT_URL, sprint.getId()));

        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.startedAt", is("2026-01-01T09:00:00Z")))
                .andExpect(jsonPath("$.endedAt", is("2026-01-14T17:00:00Z")))
                .andExpect(jsonPath("$.initialIssues", is(2)));
    }

    @Test
    @DisplayName("given sprint finished with done and unfinished issues, when requesting sprint report, then report shows state from the moment of finishing")
    void shouldReturnMetricsFromMomentOfFinishingWhenSprintIsFinished() throws Exception {
        Sprint sprint = givenSprintFinishedWithOneDoneAndOneUnfinishedIssue();

        var response = mvc.perform(get(SPRINT_REPORT_URL, sprint.getId()));

        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.completedIssues", is(1)))
                .andExpect(jsonPath("$.uncompletedIssues", is(1)))
                .andExpect(jsonPath("$.totalStoryPoints", is(26)))
                .andExpect(jsonPath("$.velocity", is(13)))
                .andExpect(jsonPath("$.uncompletedStoryPoints", is(13)));
    }

    @Test
    @DisplayName("given issue already done added to active sprint, when sprint is finished and report requested, then the issue counts as completed")
    void shouldCountIssueAsCompletedWhenItWasDoneBeforeEnteringActiveSprint() throws Exception {
        Sprint sprint = givenSprintFinishedAfterAddingDoneIssue();

        var response = mvc.perform(get(SPRINT_REPORT_URL, sprint.getId()));

        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.completedIssues", is(1)))
                .andExpect(jsonPath("$.uncompletedIssues", is(1)))
                .andExpect(jsonPath("$.velocity", is(13)));
    }

    @Test
    @DisplayName("given no sprint with given id, when requesting sprint report, then 404 with readable error is returned")
    void shouldReturnNotFoundWithErrorMessageWhenSprintDoesNotExist() throws Exception {

        var response = mvc.perform(get(SPRINT_REPORT_URL, NOT_EXISTING_SPRINT_ID));

        response.andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)))
                .andExpect(jsonPath("$.detail", is(SPRINT_DOES_NOT_EXISTS)));
    }

    @Test
    @DisplayName("given user outside sprint project, when requesting sprint report, then 404 without sprint data is returned")
    void shouldReturnNotFoundWhenUserIsNotMemberOfSprintProject() throws Exception {
        Sprint sprint = givenSprintWithDoneAndUnfinishedIssue();
        when(userService.getCurrentLoggedUser()).thenReturn(prepareAnotherUserMock());

        var response = mvc.perform(get(SPRINT_REPORT_URL, sprint.getId()));

        response.andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail", is(SPRINT_DOES_NOT_EXISTS)))
                .andExpect(jsonPath("$.sprintId").doesNotExist());
    }

    private Sprint givenSprintWithDoneAndUnfinishedIssue() {
        Project project = projectRepository.save(createProjectEntity());
        Sprint sprint = sprintRepository.save(createSprintEntity(project, TRUE));
        Set<Issue> issues = Set.of(
                issueInSprint(sprint, DONE.getStatusID()),
                issueInSprint(sprint, TO_DO.getStatusID()));
        sprint.setSprintIssues(new HashSet<>(issueRepository.saveAll(issues)));
        return sprint;
    }

    private Sprint givenSprintFinishedWithOneDoneAndOneUnfinishedIssue() {
        Project project = projectRepository.save(createProjectEntity());
        Sprint sprint = sprintRepository.save(createSprintEntity(project, FALSE));
        Issue issueToComplete = issueInSprint(sprint, IN_TESTS.getStatusID());
        Set<Issue> issues = Set.of(issueToComplete, issueInSprint(sprint, TO_DO.getStatusID()));
        sprint.setSprintIssues(new HashSet<>(issueRepository.saveAll(issues)));
        sprintService.startSprint(sprint.getId());
        issueService.changeIssueStatus(issueToComplete.getId(), DONE.getStatusID());
        sprintService.stopSprint(project.getId());
        return sprint;
    }

    private Sprint givenSprintFinishedAfterAddingDoneIssue() {
        Project project = projectRepository.save(createProjectEntity());
        Sprint sprint = sprintRepository.save(createSprintEntity(project, FALSE));
        sprint.setSprintIssues(new HashSet<>(Set.of(issueRepository.save(issueInSprint(sprint, TO_DO.getStatusID())))));
        sprintService.startSprint(sprint.getId());
        Issue doneIssue = createIssueEntityWithIssueStatus(issueStatusRepository.findById(DONE.getStatusID()).orElseThrow());
        doneIssue.setProjectID(project.getId());
        issueRepository.save(doneIssue);
        sprintService.addIssueToSprint(doneIssue.getId(), sprint.getId());
        sprintService.stopSprint(project.getId());
        return sprint;
    }

    private Sprint givenFinishedSprintWithTwoIssuesInScopeAtStart() {
        Project project = projectRepository.save(createProjectEntity());
        Sprint sprint = sprintRepository.save(createFinishedSprintEntity(project));
        sprintIssueEventRepository.saveAll(List.of(
                createSprintIssueEvent(sprint.getId(), FIRST_ISSUE_ID, SCOPE_AT_START),
                createSprintIssueEvent(sprint.getId(), SECOND_ISSUE_ID, SCOPE_AT_START),
                createSprintIssueEvent(sprint.getId(), THIRD_ISSUE_ID, ADDED)));
        return sprint;
    }

    private Issue issueInSprint(Sprint sprint, Integer statusID) {
        Issue issue = createIssueEntityWithIssueStatus(issueStatusRepository.findById(statusID).orElseThrow());
        issue.setSprint(sprint);
        issue.setProjectID(sprint.getProject().getId());
        return issue;
    }
}
