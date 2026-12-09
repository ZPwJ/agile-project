package io.github.student.agile.service;

import io.github.student.agile.exception.definition.InvalidDateRangeException;
import io.github.student.agile.exception.definition.ProjectNotFoundException;
import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.domain.SprintIssueEvent;
import io.github.student.agile.resource.dto.SprintSummaryDTO;
import io.github.student.agile.resource.mapper.SprintReportDTOMapper;
import io.github.student.agile.resource.mapper.SprintSummaryDTOMapper;
import io.github.student.agile.resource.repository.SprintIssueEventRepository;
import io.github.student.agile.resource.repository.SprintRepository;
import io.github.student.agile.resource.service.ProjectAccessService;
import io.github.student.agile.resource.service.SprintMetricsServiceImpl;
import io.github.student.agile.resource.service.SprintSummaryServiceImpl;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.ZonedDateTime;
import java.util.List;
import java.util.Set;

import static io.github.student.agile.builder.IssueBuilder.createIssueEntityWithStatusAndEstimation;
import static io.github.student.agile.builder.ProjectBuilder.createProjectEntity;
import static io.github.student.agile.builder.SprintBuilder.SPRINT_ENDED_AT;
import static io.github.student.agile.builder.SprintBuilder.SPRINT_NAME;
import static io.github.student.agile.builder.SprintBuilder.SPRINT_STARTED_AT;
import static io.github.student.agile.builder.SprintBuilder.SPRINT_START_TIME;
import static io.github.student.agile.builder.SprintBuilder.createFinishedSprintEntity;
import static io.github.student.agile.builder.SprintBuilder.createSprintEntityWithIssues;
import static io.github.student.agile.builder.SprintIssueEventBuilder.createSprintIssueEvent;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusEnum.DONE;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusEnum.TO_DO;
import static io.github.student.agile.resource.domain.dictionary.SprintIssueEventType.COMPLETED;
import static io.github.student.agile.resource.domain.dictionary.SprintIssueEventType.SCOPE_AT_START;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;

@ExtendWith(MockitoExtension.class)
class SprintSummaryServiceTest {

    private static final Integer PROJECT_ID = 7;
    private static final Integer FIRST_SPRINT_ID = 3;
    private static final Integer SECOND_SPRINT_ID = 1;
    private static final Integer THIRD_SPRINT_ID = 2;
    private static final Integer NO_ESTIMATION = null;
    private static final Integer FIRST_ISSUE_ID = 101;
    private static final Integer SECOND_ISSUE_ID = 102;
    private static final ZonedDateTime RANGE_FROM = ZonedDateTime.parse("2026-02-01T00:00:00Z");
    private static final ZonedDateTime RANGE_TO = ZonedDateTime.parse("2026-02-28T00:00:00Z");
    private static final ZonedDateTime NO_DATE = null;

    @Mock
    private ProjectAccessService projectAccessService;

    @Mock
    private SprintRepository sprintRepository;

    private final SprintIssueEventRepository sprintIssueEventRepository = mock(SprintIssueEventRepository.class);

    @Spy
    private SprintMetricsServiceImpl sprintMetricsService = new SprintMetricsServiceImpl(
            mock(ProjectAccessService.class),
            sprintIssueEventRepository,
            mock(SprintReportDTOMapper.class));

    @Spy
    private SprintSummaryDTOMapper sprintSummaryDTOMapper;

    @InjectMocks
    private SprintSummaryServiceImpl sprintSummaryService;

    @Test
    @DisplayName("given project that does not exist, when getting sprints summary, then project not found exception is thrown")
    void shouldThrowProjectNotFoundExceptionWhenProjectDoesNotExist() {
        given(projectAccessService.findAccessibleProject(PROJECT_ID)).willThrow(new ProjectNotFoundException());

        Throwable thrown = catchThrowable(() -> sprintSummaryService.getProjectSprintsSummary(PROJECT_ID));

        assertThat(thrown).isInstanceOf(ProjectNotFoundException.class);
    }

    @Test
    @DisplayName("given sprint without issues, when getting sprints summary, then the sprint is listed with zero metrics")
    void shouldListSprintWithZeroMetricsWhenSprintHasNoIssues() {
        givenProjectSprints(createSprintEntityWithIssues(FIRST_SPRINT_ID, Set.of()));

        List<SprintSummaryDTO> summary = sprintSummaryService.getProjectSprintsSummary(PROJECT_ID);

        assertThat(summary).containsExactly(
                new SprintSummaryDTO(FIRST_SPRINT_ID, SPRINT_NAME, SPRINT_START_TIME, null, null, 0, 0, 0));
    }

    @Test
    @DisplayName("given sprint with issues without estimation, when getting sprints summary, then velocity is zero")
    void shouldReturnZeroVelocityWhenIssuesHaveNoEstimation() {
        givenProjectSprints(createSprintEntityWithIssues(FIRST_SPRINT_ID, Set.of(
                createIssueEntityWithStatusAndEstimation(DONE, NO_ESTIMATION),
                createIssueEntityWithStatusAndEstimation(TO_DO, NO_ESTIMATION))));

        List<SprintSummaryDTO> summary = sprintSummaryService.getProjectSprintsSummary(PROJECT_ID);

        assertThat(summary).containsExactly(
                new SprintSummaryDTO(FIRST_SPRINT_ID, SPRINT_NAME, SPRINT_START_TIME, null, null, 1, 1, 0));
    }

    @Test
    @DisplayName("given sprints returned by repository in a given order, when getting sprints summary, then the summary keeps that order")
    void shouldKeepRepositoryOrderWhenProjectHasManySprints() {
        givenProjectSprints(
                createSprintEntityWithIssues(FIRST_SPRINT_ID, Set.of()),
                createSprintEntityWithIssues(SECOND_SPRINT_ID, Set.of()),
                createSprintEntityWithIssues(THIRD_SPRINT_ID, Set.of()));

        List<SprintSummaryDTO> summary = sprintSummaryService.getProjectSprintsSummary(PROJECT_ID);

        assertThat(summary).extracting(SprintSummaryDTO::id)
                .containsExactly(FIRST_SPRINT_ID, SECOND_SPRINT_ID, THIRD_SPRINT_ID);
    }

    @Test
    @DisplayName("given finished sprint whose issues were detached on stop, when getting sprints summary, then metrics come from sprint events")
    void shouldListFinishedSprintWithMetricsFromEventsWhenIssuesWereDetached() {
        givenProjectSprints(finishedSprint(FIRST_SPRINT_ID));
        givenEventsOfFinishedSprints(List.of(FIRST_SPRINT_ID),
                createSprintIssueEvent(FIRST_SPRINT_ID, FIRST_ISSUE_ID, SCOPE_AT_START, 5),
                createSprintIssueEvent(FIRST_SPRINT_ID, SECOND_ISSUE_ID, SCOPE_AT_START, 3),
                createSprintIssueEvent(FIRST_SPRINT_ID, FIRST_ISSUE_ID, COMPLETED, 5));

        List<SprintSummaryDTO> summary = sprintSummaryService.getProjectSprintsSummary(PROJECT_ID);

        assertThat(summary).containsExactly(new SprintSummaryDTO(
                FIRST_SPRINT_ID, SPRINT_NAME, SPRINT_START_TIME, SPRINT_STARTED_AT, SPRINT_ENDED_AT, 1, 1, 5));
    }

    @Test
    @DisplayName("given finished and planned sprint, when getting sprints summary, then the planned sprint keeps metrics from its current issues")
    void shouldKeepIssueMetricsForPlannedSprintWhenProjectAlsoHasFinishedSprint() {
        givenProjectSprints(
                finishedSprint(FIRST_SPRINT_ID),
                createSprintEntityWithIssues(SECOND_SPRINT_ID, Set.of(
                        createIssueEntityWithStatusAndEstimation(DONE, 2),
                        createIssueEntityWithStatusAndEstimation(TO_DO, 3))));
        givenEventsOfFinishedSprints(List.of(FIRST_SPRINT_ID),
                createSprintIssueEvent(FIRST_SPRINT_ID, FIRST_ISSUE_ID, COMPLETED, 5));

        List<SprintSummaryDTO> summary = sprintSummaryService.getProjectSprintsSummary(PROJECT_ID);

        assertThat(summary).containsExactly(
                new SprintSummaryDTO(FIRST_SPRINT_ID, SPRINT_NAME, SPRINT_START_TIME, SPRINT_STARTED_AT, SPRINT_ENDED_AT, 1, 0, 5),
                new SprintSummaryDTO(SECOND_SPRINT_ID, SPRINT_NAME, SPRINT_START_TIME, null, null, 1, 1, 2));
    }

    @Test
    @DisplayName("given from date later than to date, when getting sprints summary, then invalid date range exception is thrown before any repository is queried")
    void shouldThrowInvalidDateRangeExceptionWhenFromIsLaterThanTo() {

        Throwable thrown = catchThrowable(() -> sprintSummaryService.getProjectSprintsSummary(PROJECT_ID, RANGE_TO, RANGE_FROM));

        assertThat(thrown).isInstanceOf(InvalidDateRangeException.class);
        then(projectAccessService).shouldHaveNoInteractions();
        then(sprintRepository).shouldHaveNoInteractions();
    }

    @Test
    @DisplayName("given from date equal to to date, when getting sprints summary, then sprints overlapping that moment are returned")
    void shouldReturnSprintsWhenFromIsEqualToTo() {
        givenProjectSprintsInRange(RANGE_FROM, RANGE_FROM, createSprintEntityWithIssues(FIRST_SPRINT_ID, Set.of()));

        List<SprintSummaryDTO> summary = sprintSummaryService.getProjectSprintsSummary(PROJECT_ID, RANGE_FROM, RANGE_FROM);

        assertThat(summary).extracting(SprintSummaryDTO::id).containsExactly(FIRST_SPRINT_ID);
    }

    @Test
    @DisplayName("given date range, when getting sprints summary, then sprints returned by repository for that range are listed in repository order")
    void shouldListSprintsOfRangeInRepositoryOrderWhenRangeIsGiven() {
        givenProjectSprintsInRange(RANGE_FROM, RANGE_TO,
                createSprintEntityWithIssues(FIRST_SPRINT_ID, Set.of()),
                createSprintEntityWithIssues(SECOND_SPRINT_ID, Set.of()));

        List<SprintSummaryDTO> summary = sprintSummaryService.getProjectSprintsSummary(PROJECT_ID, RANGE_FROM, RANGE_TO);

        assertThat(summary).extracting(SprintSummaryDTO::id).containsExactly(FIRST_SPRINT_ID, SECOND_SPRINT_ID);
    }

    @Test
    @DisplayName("given project that does not exist and valid date range, when getting sprints summary, then project not found exception is thrown")
    void shouldThrowProjectNotFoundExceptionWhenProjectDoesNotExistAndRangeIsValid() {
        given(projectAccessService.findAccessibleProject(PROJECT_ID)).willThrow(new ProjectNotFoundException());

        Throwable thrown = catchThrowable(() -> sprintSummaryService.getProjectSprintsSummary(PROJECT_ID, RANGE_FROM, RANGE_TO));

        assertThat(thrown).isInstanceOf(ProjectNotFoundException.class);
    }

    @Test
    @DisplayName("given finished sprint inside date range, when getting sprints summary, then its metrics come from sprint events")
    void shouldListFinishedSprintWithMetricsFromEventsWhenItIsInsideRange() {
        givenProjectSprintsInRange(SPRINT_STARTED_AT, SPRINT_ENDED_AT, finishedSprint(FIRST_SPRINT_ID));
        givenEventsOfFinishedSprints(List.of(FIRST_SPRINT_ID),
                createSprintIssueEvent(FIRST_SPRINT_ID, FIRST_ISSUE_ID, SCOPE_AT_START, 5),
                createSprintIssueEvent(FIRST_SPRINT_ID, FIRST_ISSUE_ID, COMPLETED, 5));

        List<SprintSummaryDTO> summary = sprintSummaryService.getProjectSprintsSummary(PROJECT_ID, SPRINT_STARTED_AT, SPRINT_ENDED_AT);

        assertThat(summary).containsExactly(new SprintSummaryDTO(
                FIRST_SPRINT_ID, SPRINT_NAME, SPRINT_START_TIME, SPRINT_STARTED_AT, SPRINT_ENDED_AT, 1, 0, 5));
    }

    private static Sprint finishedSprint(Integer id) {
        Sprint sprint = createFinishedSprintEntity(null);
        sprint.setId(id);
        return sprint;
    }

    private void givenEventsOfFinishedSprints(List<Integer> sprintIds, SprintIssueEvent... events) {
        given(sprintIssueEventRepository.findAllBySprintIdInOrderByOccurredAtAscIdAsc(sprintIds)).willReturn(List.of(events));
    }

    private void givenProjectSprints(Sprint... sprints) {
        givenProjectSprintsInRange(NO_DATE, NO_DATE, sprints);
    }

    private void givenProjectSprintsInRange(ZonedDateTime from, ZonedDateTime to, Sprint... sprints) {
        Project project = createProjectEntity();
        project.setId(PROJECT_ID);
        given(projectAccessService.findAccessibleProject(PROJECT_ID)).willReturn(project);
        given(sprintRepository.findAllWithIssuesByProjectIdOverlapping(PROJECT_ID, from, to)).willReturn(List.of(sprints));
    }
}
