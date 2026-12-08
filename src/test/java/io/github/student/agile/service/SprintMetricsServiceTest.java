package io.github.student.agile.service;

import io.github.student.agile.exception.definition.SprintNotFoundException;
import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.domain.SprintIssueEvent;
import io.github.student.agile.resource.domain.SprintMetrics;
import io.github.student.agile.resource.dto.SprintReportDTO;
import io.github.student.agile.resource.mapper.SprintReportDTOMapper;
import io.github.student.agile.resource.repository.SprintIssueEventRepository;
import io.github.student.agile.resource.repository.SprintRepository;
import io.github.student.agile.resource.service.SprintMetricsServiceImpl;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;

import static io.github.student.agile.builder.IssueBuilder.createIssueEntity;
import static io.github.student.agile.builder.IssueBuilder.createIssueEntityWithStatusAndEstimation;
import static io.github.student.agile.builder.ProjectBuilder.createProjectEntity;
import static io.github.student.agile.builder.SprintBuilder.createFinishedSprintEntity;
import static io.github.student.agile.builder.SprintBuilder.createSprintEntity;
import static io.github.student.agile.builder.SprintIssueEventBuilder.createSprintIssueEvent;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusEnum.DONE;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusEnum.IN_PROGRESS;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusEnum.TO_DO;
import static io.github.student.agile.resource.domain.dictionary.SprintIssueEventType.ADDED;
import static io.github.student.agile.resource.domain.dictionary.SprintIssueEventType.COMPLETED;
import static io.github.student.agile.resource.domain.dictionary.SprintIssueEventType.REMOVED;
import static io.github.student.agile.resource.domain.dictionary.SprintIssueEventType.SCOPE_AT_START;
import static java.lang.Boolean.FALSE;
import static java.lang.Boolean.TRUE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SprintMetricsServiceTest {

    private static final Integer NOT_EXISTING_SPRINT_ID = -1;
    private static final Integer SPRINT_ID = 7;
    private static final Integer FIRST_ISSUE_ID = 101;
    private static final Integer SECOND_ISSUE_ID = 102;
    private static final Integer THIRD_ISSUE_ID = 103;

    @Mock
    private SprintRepository sprintRepository;

    @Mock
    private SprintIssueEventRepository sprintIssueEventRepository;

    @Spy
    private SprintReportDTOMapper sprintReportDTOMapper;

    @InjectMocks
    private SprintMetricsServiceImpl sprintMetricsService;

    @Test
    @DisplayName("given no issues, when calculating sprint metrics, then all metrics are zero")
    void shouldReturnZeroMetricsWhenThereAreNoIssues() {
        List<Issue> issues = List.of();

        SprintMetrics metrics = sprintMetricsService.calculate(issues);

        assertEquals(new SprintMetrics(0, 0, 0, 0, 0), metrics);
    }

    @Test
    @DisplayName("given done and unfinished issues, when calculating sprint metrics, then velocity sums only done story points")
    void shouldSumOnlyDoneStoryPointsInVelocityWhenThereAreUnfinishedIssues() {
        List<Issue> issues = List.of(
                createIssueEntityWithStatusAndEstimation(DONE, 3),
                createIssueEntityWithStatusAndEstimation(DONE, 5),
                createIssueEntityWithStatusAndEstimation(IN_PROGRESS, 8),
                createIssueEntityWithStatusAndEstimation(TO_DO, 2));

        SprintMetrics metrics = sprintMetricsService.calculate(issues);

        assertEquals(new SprintMetrics(2, 2, 18, 8, 10), metrics);
    }

    @Test
    @DisplayName("given issues without estimation, when calculating sprint metrics, then those issues count as zero story points")
    void shouldCountZeroStoryPointsWhenIssuesHaveNoEstimation() {
        List<Issue> issues = List.of(
                createIssueEntityWithStatusAndEstimation(DONE, null),
                createIssueEntityWithStatusAndEstimation(DONE, 5),
                createIssueEntityWithStatusAndEstimation(TO_DO, null));

        SprintMetrics metrics = sprintMetricsService.calculate(issues);

        assertEquals(new SprintMetrics(2, 1, 5, 5, 0), metrics);
    }

    @Test
    @DisplayName("given issue without status, when calculating sprint metrics, then the issue counts as uncompleted")
    void shouldCountIssueAsUncompletedWhenIssueHasNoStatus() {
        List<Issue> issues = List.of(createIssueEntity());

        SprintMetrics metrics = sprintMetricsService.calculate(issues);

        assertEquals(new SprintMetrics(0, 1, 13, 0, 13), metrics);
    }

    @Test
    @DisplayName("given finished sprint with completed, unfinished and added issues, when calculating sprint metrics, then metrics come from sprint events")
    void shouldCalculateMetricsFromEventsWhenSprintIsFinished() {
        Sprint sprint = givenFinishedSprintWithEvents(
                createSprintIssueEvent(SPRINT_ID, FIRST_ISSUE_ID, SCOPE_AT_START, 5),
                createSprintIssueEvent(SPRINT_ID, SECOND_ISSUE_ID, SCOPE_AT_START, 3),
                createSprintIssueEvent(SPRINT_ID, FIRST_ISSUE_ID, COMPLETED, 5),
                createSprintIssueEvent(SPRINT_ID, THIRD_ISSUE_ID, ADDED, 8));

        SprintMetrics metrics = sprintMetricsService.calculate(sprint);

        assertEquals(new SprintMetrics(1, 2, 16, 5, 11), metrics);
    }

    @Test
    @DisplayName("given finished sprint with issue removed during sprint, when calculating sprint metrics, then removed issue is not counted")
    void shouldSkipRemovedIssueWhenSprintIsFinished() {
        Sprint sprint = givenFinishedSprintWithEvents(
                createSprintIssueEvent(SPRINT_ID, FIRST_ISSUE_ID, SCOPE_AT_START, 5),
                createSprintIssueEvent(SPRINT_ID, SECOND_ISSUE_ID, SCOPE_AT_START, 3),
                createSprintIssueEvent(SPRINT_ID, SECOND_ISSUE_ID, REMOVED, 3));

        SprintMetrics metrics = sprintMetricsService.calculate(sprint);

        assertEquals(new SprintMetrics(0, 1, 5, 0, 5), metrics);
    }

    @Test
    @DisplayName("given finished sprint with issue removed and added again, when calculating sprint metrics, then issue is counted once")
    void shouldCountIssueOnceWhenItWasRemovedAndAddedAgain() {
        Sprint sprint = givenFinishedSprintWithEvents(
                createSprintIssueEvent(SPRINT_ID, FIRST_ISSUE_ID, SCOPE_AT_START, 5),
                createSprintIssueEvent(SPRINT_ID, FIRST_ISSUE_ID, REMOVED, 5),
                createSprintIssueEvent(SPRINT_ID, FIRST_ISSUE_ID, ADDED, 8));

        SprintMetrics metrics = sprintMetricsService.calculate(sprint);

        assertEquals(new SprintMetrics(0, 1, 8, 0, 8), metrics);
    }

    @Test
    @DisplayName("given finished sprint with issue without estimation, when calculating sprint metrics, then issue counts with zero story points")
    void shouldCountZeroStoryPointsWhenEventHasNoEstimation() {
        Sprint sprint = givenFinishedSprintWithEvents(
                createSprintIssueEvent(SPRINT_ID, FIRST_ISSUE_ID, SCOPE_AT_START, null),
                createSprintIssueEvent(SPRINT_ID, FIRST_ISSUE_ID, COMPLETED, null));

        SprintMetrics metrics = sprintMetricsService.calculate(sprint);

        assertEquals(new SprintMetrics(1, 0, 0, 0, 0), metrics);
    }

    @Test
    @DisplayName("given active sprint, when calculating sprint metrics, then metrics come from current sprint issues")
    void shouldCalculateMetricsFromSprintIssuesWhenSprintIsNotFinished() {
        Sprint sprint = createSprintEntity(createProjectEntity(), TRUE);
        sprint.setSprintIssues(new HashSet<>(List.of(
                createIssueEntityWithStatusAndEstimation(DONE, 3),
                createIssueEntityWithStatusAndEstimation(TO_DO, 5))));

        SprintMetrics metrics = sprintMetricsService.calculate(sprint);

        assertEquals(new SprintMetrics(1, 1, 8, 3, 5), metrics);
    }

    @Test
    @DisplayName("given no sprint with given id, when getting sprint report, then sprint not found exception is thrown")
    void shouldThrowSprintNotFoundExceptionWhenSprintDoesNotExist() {
        when(sprintRepository.findById(NOT_EXISTING_SPRINT_ID)).thenReturn(Optional.empty());

        assertThrows(SprintNotFoundException.class, () -> sprintMetricsService.getSprintReport(NOT_EXISTING_SPRINT_ID));
    }

    @Test
    @DisplayName("given started sprint with recorded scope at start, when getting sprint report, then initial issue count comes from scope at start events")
    void shouldReturnInitialIssueCountFromScopeAtStartEventsWhenSprintWasStarted() {
        givenSprint(createFinishedSprintEntity(createProjectEntity()));
        when(sprintIssueEventRepository.countBySprintIdAndType(SPRINT_ID, SCOPE_AT_START)).thenReturn(3L);

        SprintReportDTO report = sprintMetricsService.getSprintReport(SPRINT_ID);

        assertEquals(3, report.initialIssues());
    }

    @Test
    @DisplayName("given started sprint without recorded scope at start, when getting sprint report, then initial issue count is unknown")
    void shouldReturnNoInitialIssueCountWhenSprintHasNoScopeAtStartHistory() {
        givenSprint(createFinishedSprintEntity(createProjectEntity()));
        when(sprintIssueEventRepository.countBySprintIdAndType(SPRINT_ID, SCOPE_AT_START)).thenReturn(0L);

        SprintReportDTO report = sprintMetricsService.getSprintReport(SPRINT_ID);

        assertNull(report.initialIssues());
    }

    @Test
    @DisplayName("given sprint not started yet, when getting sprint report, then initial issue count is unknown")
    void shouldReturnNoInitialIssueCountWhenSprintWasNotStarted() {
        givenSprint(createSprintEntity(createProjectEntity(), FALSE));

        SprintReportDTO report = sprintMetricsService.getSprintReport(SPRINT_ID);

        assertNull(report.initialIssues());
    }

    private Sprint givenFinishedSprintWithEvents(SprintIssueEvent... events) {
        Sprint sprint = createFinishedSprintEntity(createProjectEntity());
        sprint.setId(SPRINT_ID);
        when(sprintIssueEventRepository.findAllBySprintIdOrderByOccurredAtAscIdAsc(SPRINT_ID)).thenReturn(List.of(events));
        return sprint;
    }

    private void givenSprint(Sprint sprint) {
        sprint.setId(SPRINT_ID);
        when(sprintRepository.findById(SPRINT_ID)).thenReturn(Optional.of(sprint));
    }
}
