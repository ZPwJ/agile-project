package io.github.student.agile.integration;

import io.github.student.agile.config.TestConfiguration;
import io.github.student.agile.exception.handler.ApiExceptionHandler;
import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.repository.IssueRepository;
import io.github.student.agile.resource.repository.IssueStatusRepository;
import io.github.student.agile.resource.repository.ProjectRepository;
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
import org.springframework.test.web.servlet.ResultActions;

import java.time.ZonedDateTime;
import java.util.HashSet;
import java.util.Set;

import static io.github.student.agile.builder.IssueBuilder.createIssueEntityWithIssueStatus;
import static io.github.student.agile.builder.ProjectBuilder.createProjectEntity;
import static io.github.student.agile.builder.SprintBuilder.createSprintEntity;
import static io.github.student.agile.builder.UserBuilder.createCurrentLoggedInUser;
import static io.github.student.agile.builder.UserBuilder.prepareAnotherUserMock;
import static io.github.student.agile.builder.SprintBuilder.createSprintEntityWithPeriod;
import static io.github.student.agile.config.TestConfiguration.FIXED_NOW;
import static java.time.ZoneOffset.UTC;
import static java.time.format.DateTimeFormatter.ISO_OFFSET_DATE_TIME;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.INVALID_DATE_RANGE;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.PROJECT_DOES_NOT_EXISTS;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.DONE;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.IN_TESTS;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.TO_DO;
import static java.lang.Boolean.FALSE;
import static java.lang.Boolean.TRUE;
import static org.hamcrest.Matchers.hasSize;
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
class ProjectSprintSummaryRestControllerIntegrationTest {

    private static final String PROJECT_SPRINTS_SUMMARY_URL = "/api/projects/{id}/sprints/summary";
    private static final int NOT_EXISTING_PROJECT_ID = -1;
    private static final ZonedDateTime EARLIER_START = ZonedDateTime.parse("2026-01-05T09:00:00Z");
    private static final ZonedDateTime LATER_START = ZonedDateTime.parse("2026-01-19T09:00:00Z");
    private static final ZonedDateTime RANGE_FROM = ZonedDateTime.parse("2026-02-01T00:00:00Z");
    private static final ZonedDateTime RANGE_TO = ZonedDateTime.parse("2026-02-28T00:00:00Z");
    private static final ZonedDateTime NO_DATE = null;

    @Autowired
    private MockMvc mvc;

    @MockBean
    private UserService userService;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private SprintRepository sprintRepository;

    @BeforeEach
    void setUp() {
        when(userService.getCurrentLoggedUser()).thenReturn(createCurrentLoggedInUser());
    }

    @Autowired
    private IssueRepository issueRepository;

    @Autowired
    private IssueStatusRepository issueStatusRepository;

    @Autowired
    private SprintService sprintService;

    @Autowired
    private IssueService issueService;

    @Test
    @DisplayName("given project with active sprints, when requesting sprints summary, then 200 with sprints ordered from the earliest is returned")
    void shouldReturnSprintsOrderedFromEarliestWhenProjectHasActiveSprints() throws Exception {
        Project project = projectRepository.save(createProjectEntity());
        Sprint later = saveActiveSprint(project, LATER_START);
        Sprint earlier = saveActiveSprint(project, EARLIER_START);

        var response = mvc.perform(get(PROJECT_SPRINTS_SUMMARY_URL, project.getId()));

        response.andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].id", is(earlier.getId())))
                .andExpect(jsonPath("$[1].id", is(later.getId())));
    }

    @Test
    @DisplayName("given sprints of two projects, when requesting sprints summary of one project, then sprints of the other project are not returned")
    void shouldNotReturnOtherProjectSprintsWhenAnotherProjectHasSprints() throws Exception {
        Project project = projectRepository.save(createProjectEntity());
        Project anotherProject = projectRepository.save(createProjectEntity());
        Sprint ownSprint = saveActiveSprint(project, EARLIER_START);
        saveActiveSprint(anotherProject, EARLIER_START);

        var response = mvc.perform(get(PROJECT_SPRINTS_SUMMARY_URL, project.getId()));

        response.andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id", is(ownSprint.getId())));
    }

    @Test
    @DisplayName("given sprint finished with done and unfinished issues, when requesting sprints summary, then the sprint shows metrics from the moment of finishing")
    void shouldReturnMetricsFromMomentOfFinishingWhenSprintIsFinished() throws Exception {
        Project project = projectRepository.save(createProjectEntity());
        Sprint sprint = givenSprintFinishedWithOneDoneAndOneUnfinishedIssue(project);

        var response = mvc.perform(get(PROJECT_SPRINTS_SUMMARY_URL, project.getId()));

        response.andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id", is(sprint.getId())))
                .andExpect(jsonPath("$[0].completedIssues", is(1)))
                .andExpect(jsonPath("$[0].uncompletedIssues", is(1)))
                .andExpect(jsonPath("$[0].velocity", is(13)));
    }

    @Test
    @DisplayName("given finished and active sprint in one project, when requesting sprints summary, then the finished sprint comes from events and the active one from its current issues")
    void shouldCalculateFinishedSprintFromEventsAndActiveFromIssuesWhenProjectHasBoth() throws Exception {
        Project project = projectRepository.save(createProjectEntity());
        Sprint finished = givenSprintFinishedWithOneDoneAndOneUnfinishedIssue(project);
        Sprint active = saveActiveSprint(project, LATER_START);
        active.setSprintIssues(new HashSet<>(Set.of(issueRepository.save(issueInSprint(active, DONE.getStatusID())))));

        var response = mvc.perform(get(PROJECT_SPRINTS_SUMMARY_URL, project.getId()));

        response.andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].id", is(finished.getId())))
                .andExpect(jsonPath("$[0].completedIssues", is(1)))
                .andExpect(jsonPath("$[0].uncompletedIssues", is(1)))
                .andExpect(jsonPath("$[0].velocity", is(13)))
                .andExpect(jsonPath("$[1].id", is(active.getId())))
                .andExpect(jsonPath("$[1].completedIssues", is(1)))
                .andExpect(jsonPath("$[1].uncompletedIssues", is(0)))
                .andExpect(jsonPath("$[1].velocity", is(13)));
    }

    @Test
    @DisplayName("given no project with given id, when requesting sprints summary, then 404 with readable error is returned")
    void shouldReturnNotFoundWithErrorMessageWhenProjectDoesNotExist() throws Exception {

        var response = mvc.perform(get(PROJECT_SPRINTS_SUMMARY_URL, NOT_EXISTING_PROJECT_ID));

        response.andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)))
                .andExpect(jsonPath("$.detail", is(PROJECT_DOES_NOT_EXISTS)));
    }

    @Test
    @DisplayName("given user outside project, when requesting sprints summary, then 404 without sprints is returned")
    void shouldReturnNotFoundWhenUserIsNotProjectMember() throws Exception {
        Project project = projectRepository.save(createProjectEntity());
        saveActiveSprint(project, EARLIER_START);
        when(userService.getCurrentLoggedUser()).thenReturn(prepareAnotherUserMock());

        var response = mvc.perform(get(PROJECT_SPRINTS_SUMMARY_URL, project.getId()));

        response.andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail", is(PROJECT_DOES_NOT_EXISTS)));
    }

    @Test
    @DisplayName("given sprints before, inside and after the date range, when requesting sprints summary from and to dates, then only the sprint inside the range is returned")
    void shouldReturnOnlySprintsOverlappingRangeWhenFromAndToAreGiven() throws Exception {
        Project project = projectRepository.save(createProjectEntity());
        saveSprintWithPeriod(project, RANGE_FROM.minusDays(20), RANGE_FROM.minusDays(6));
        Sprint inside = saveSprintWithPeriod(project, RANGE_FROM.plusDays(2), RANGE_FROM.plusDays(16));
        saveSprintWithPeriod(project, RANGE_TO.plusDays(2), NO_DATE);

        var response = requestSummaryInRange(project.getId(), RANGE_FROM, RANGE_TO);

        response.andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id", is(inside.getId())));
    }

    @Test
    @DisplayName("given sprints ending exactly at from and starting exactly at to, when requesting sprints summary in the range, then both are returned and sprints just outside are not")
    void shouldReturnSprintsTouchingBoundariesWhenTheyEndAtFromOrStartAtTo() throws Exception {
        Project project = projectRepository.save(createProjectEntity());
        saveSprintWithPeriod(project, RANGE_FROM.minusDays(14), RANGE_FROM.minusSeconds(1));
        Sprint endingAtFrom = saveSprintWithPeriod(project, RANGE_FROM.minusDays(13), RANGE_FROM);
        Sprint startingAtTo = saveSprintWithPeriod(project, RANGE_TO, NO_DATE);
        saveSprintWithPeriod(project, RANGE_TO.plusSeconds(1), NO_DATE);

        var response = requestSummaryInRange(project.getId(), RANGE_FROM, RANGE_TO);

        response.andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].id", is(endingAtFrom.getId())))
                .andExpect(jsonPath("$[1].id", is(startingAtTo.getId())));
    }

    @Test
    @DisplayName("given sprint started before the range and not ended, when requesting sprints summary in the range, then the sprint is returned")
    void shouldReturnOpenEndedSprintWhenItStartedBeforeRange() throws Exception {
        Project project = projectRepository.save(createProjectEntity());
        Sprint openEnded = saveSprintWithPeriod(project, RANGE_FROM.minusDays(3), NO_DATE);

        var response = requestSummaryInRange(project.getId(), RANGE_FROM, RANGE_TO);

        response.andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id", is(openEnded.getId())));
    }

    @Test
    @DisplayName("given sprint without any dates, when requesting sprints summary in a date range, then the sprint is not returned")
    void shouldNotReturnSprintWithoutDatesWhenRangeIsGiven() throws Exception {
        Project project = projectRepository.save(createProjectEntity());
        sprintRepository.save(createSprintEntityWithPeriod(project, NO_DATE, NO_DATE, NO_DATE));
        Sprint inside = saveSprintWithPeriod(project, RANGE_FROM.plusDays(2), RANGE_FROM.plusDays(16));

        var response = requestSummaryInRange(project.getId(), RANGE_FROM, RANGE_TO);

        response.andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id", is(inside.getId())));
    }

    @Test
    @DisplayName("given sprints of two projects inside the date range, when requesting sprints summary of one project in the range, then sprints of the other project are not returned")
    void shouldNotReturnOtherProjectSprintsWhenFilteringByRange() throws Exception {
        Project project = projectRepository.save(createProjectEntity());
        Project anotherProject = projectRepository.save(createProjectEntity());
        Sprint ownSprint = saveSprintWithPeriod(project, RANGE_FROM.plusDays(2), RANGE_FROM.plusDays(16));
        saveSprintWithPeriod(anotherProject, RANGE_FROM.plusDays(2), RANGE_FROM.plusDays(16));

        var response = requestSummaryInRange(project.getId(), RANGE_FROM, RANGE_TO);

        response.andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id", is(ownSprint.getId())));
    }

    @Test
    @DisplayName("given sprint finished inside the date range, when requesting sprints summary in the range, then the sprint keeps metrics from the moment of finishing")
    void shouldKeepMetricsFromMomentOfFinishingWhenFinishedSprintIsInsideRange() throws Exception {
        Project project = projectRepository.save(createProjectEntity());
        Sprint sprint = givenSprintFinishedWithOneDoneAndOneUnfinishedIssue(project);
        ZonedDateTime finishedAt = FIXED_NOW.atZone(UTC);

        var response = requestSummaryInRange(project.getId(), finishedAt.minusDays(1), finishedAt.plusDays(1));

        response.andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id", is(sprint.getId())))
                .andExpect(jsonPath("$[0].completedIssues", is(1)))
                .andExpect(jsonPath("$[0].uncompletedIssues", is(1)))
                .andExpect(jsonPath("$[0].velocity", is(13)));
    }

    @Test
    @DisplayName("given no project with given id, when requesting sprints summary in a valid date range, then 404 with readable error is returned")
    void shouldReturnNotFoundWhenProjectDoesNotExistAndRangeIsValid() throws Exception {

        var response = requestSummaryInRange(NOT_EXISTING_PROJECT_ID, RANGE_FROM, RANGE_TO);

        response.andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)))
                .andExpect(jsonPath("$.detail", is(PROJECT_DOES_NOT_EXISTS)));
    }

    @Test
    @DisplayName("given from date later than to date, when requesting sprints summary, then 400 with readable error is returned")
    void shouldReturnBadRequestWithErrorMessageWhenFromIsLaterThanTo() throws Exception {
        Project project = projectRepository.save(createProjectEntity());

        var response = requestSummaryInRange(project.getId(), RANGE_TO, RANGE_FROM);

        response.andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.detail", is(INVALID_DATE_RANGE)));
    }

    @Test
    @DisplayName("given no project with given id and from date later than to date, when requesting sprints summary, then 400 is returned before checking the project")
    void shouldReturnBadRequestWhenFromIsLaterThanToAndProjectDoesNotExist() throws Exception {

        var response = requestSummaryInRange(NOT_EXISTING_PROJECT_ID, RANGE_TO, RANGE_FROM);

        response.andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", is(INVALID_DATE_RANGE)));
    }

    private ResultActions requestSummaryInRange(Integer projectId, ZonedDateTime from, ZonedDateTime to) throws Exception {
        return mvc.perform(get(PROJECT_SPRINTS_SUMMARY_URL, projectId)
                .param("from", from.format(ISO_OFFSET_DATE_TIME))
                .param("to", to.format(ISO_OFFSET_DATE_TIME)));
    }

    private Sprint saveSprintWithPeriod(Project project, ZonedDateTime startedAt, ZonedDateTime endedAt) {
        return sprintRepository.save(createSprintEntityWithPeriod(project, startedAt, startedAt, endedAt));
    }

    private Sprint saveActiveSprint(Project project, ZonedDateTime startDate) {
        Sprint sprint = createSprintEntity(project, TRUE);
        sprint.setStartDate(startDate);
        return sprintRepository.save(sprint);
    }

    private Sprint givenSprintFinishedWithOneDoneAndOneUnfinishedIssue(Project project) {
        Sprint sprint = createSprintEntity(project, FALSE);
        sprint.setStartDate(EARLIER_START);
        sprintRepository.save(sprint);
        Issue issueToComplete = issueInSprint(sprint, IN_TESTS.getStatusID());
        Set<Issue> issues = Set.of(issueToComplete, issueInSprint(sprint, TO_DO.getStatusID()));
        sprint.setSprintIssues(new HashSet<>(issueRepository.saveAll(issues)));
        sprintService.startSprint(sprint.getId());
        issueService.changeIssueStatus(issueToComplete.getId(), DONE.getStatusID());
        sprintService.stopSprint(project.getId());
        return sprint;
    }

    private Issue issueInSprint(Sprint sprint, Integer statusID) {
        Issue issue = createIssueEntityWithIssueStatus(issueStatusRepository.findById(statusID).orElseThrow());
        issue.setSprint(sprint);
        issue.setProjectID(sprint.getProject().getId());
        return issue;
    }
}
