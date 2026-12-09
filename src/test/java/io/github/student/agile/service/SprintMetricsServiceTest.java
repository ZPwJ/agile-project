package io.github.student.agile.service;

import io.github.student.agile.exception.definition.SprintNotFoundException;
import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.domain.SprintIssueEvent;
import io.github.student.agile.resource.domain.SprintMetrics;
import io.github.student.agile.resource.dto.SprintReportDTO;
import io.github.student.agile.resource.mapper.SprintReportDTOMapper;
import io.github.student.agile.resource.repository.SprintIssueEventRepository;
import io.github.student.agile.resource.service.ProjectAccessService;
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
import java.util.Map;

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
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SprintMetricsServiceTest {

    private static final Integer NOT_EXISTING_SPRINT_ID = -1;
    private static final Integer SPRINT_ID = 7;
    private static final Integer OTHER_SPRINT_ID = 8;
    private static final Integer FIRST_ISSUE_ID = 101;
    private static final Integer SECOND_ISSUE_ID = 102;
    private static final Integer THIRD_ISSUE_ID = 103;

    @Mock
    private ProjectAccessService projectAccessService;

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
    @DisplayName("given finished and active sprints, when calculating metrics of all sprints, then the finished sprint comes from events and the active one from its issues")
    void shouldCalculateFinishedSprintsFromEventsAndOthersFromIssuesWhenSprintsAreMixed() {
        Sprint finished = finishedSprint(SPRINT_ID);
        Sprint active = activeSprint(OTHER_SPRINT_ID,
                createIssueEntityWithStatusAndEstimation(DONE, 3),
                createIssueEntityWithStatusAndEstimation(TO_DO, 5));
        givenEventsOfSprints(List.of(SPRINT_ID),
                createSprintIssueEvent(SPRINT_ID, FIRST_ISSUE_ID, SCOPE_AT_START, 5),
                createSprintIssueEvent(SPRINT_ID, FIRST_ISSUE_ID, COMPLETED, 5));

        Map<Integer, SprintMetrics> metrics = sprintMetricsService.calculateAll(List.of(finished, active));

        assertThat(metrics).containsExactlyInAnyOrderEntriesOf(Map.of(
                SPRINT_ID, new SprintMetrics(1, 0, 5, 5, 0),
                OTHER_SPRINT_ID, new SprintMetrics(1, 1, 8, 3, 5)));
    }

    @Test
    @DisplayName("given issue completed in one finished sprint and unfinished in another, when calculating metrics of all sprints, then each sprint counts its own events")
    void shouldGroupEventsBySprintWhenManySprintsAreFinished() {
        Sprint first = finishedSprint(SPRINT_ID);
        Sprint second = finishedSprint(OTHER_SPRINT_ID);
        givenEventsOfSprints(List.of(SPRINT_ID, OTHER_SPRINT_ID),
                createSprintIssueEvent(SPRINT_ID, FIRST_ISSUE_ID, SCOPE_AT_START, 5),
                createSprintIssueEvent(OTHER_SPRINT_ID, FIRST_ISSUE_ID, SCOPE_AT_START, 5),
                createSprintIssueEvent(SPRINT_ID, FIRST_ISSUE_ID, COMPLETED, 5));

        Map<Integer, SprintMetrics> metrics = sprintMetricsService.calculateAll(List.of(first, second));

        assertThat(metrics).containsExactlyInAnyOrderEntriesOf(Map.of(
                SPRINT_ID, new SprintMetrics(1, 0, 5, 5, 0),
                OTHER_SPRINT_ID, new SprintMetrics(0, 1, 5, 0, 5)));
    }

    @Test
    @DisplayName("given finished sprint without events, when calculating metrics of all sprints, then its metrics are zero")
    void shouldReturnZeroMetricsWhenFinishedSprintHasNoEvents() {
        Sprint finished = finishedSprint(SPRINT_ID);
        givenEventsOfSprints(List.of(SPRINT_ID));

        Map<Integer, SprintMetrics> metrics = sprintMetricsService.calculateAll(List.of(finished));

        assertThat(metrics).containsExactlyEntriesOf(Map.of(SPRINT_ID, new SprintMetrics(0, 0, 0, 0, 0)));
    }

    @Test
    @DisplayName("given many finished sprints, when calculating metrics of all sprints, then events are loaded once for all of them")
    void shouldLoadEventsOnceWhenManySprintsAreFinished() {
        List<Sprint> sprints = List.of(finishedSprint(SPRINT_ID), finishedSprint(OTHER_SPRINT_ID));
        givenEventsOfSprints(List.of(SPRINT_ID, OTHER_SPRINT_ID));

        sprintMetricsService.calculateAll(sprints);

        then(sprintIssueEventRepository).should(times(1))
                .findAllBySprintIdInOrderByOccurredAtAscIdAsc(List.of(SPRINT_ID, OTHER_SPRINT_ID));
        then(sprintIssueEventRepository).shouldHaveNoMoreInteractions();
    }

    @Test
    @DisplayName("given no finished sprint, when calculating metrics of all sprints, then events are not loaded")
    void shouldNotQueryEventsWhenNoSprintIsFinished() {
        Sprint active = activeSprint(SPRINT_ID, createIssueEntityWithStatusAndEstimation(DONE, 3));

        sprintMetricsService.calculateAll(List.of(active));

        then(sprintIssueEventRepository).shouldHaveNoInteractions();
    }

    @Test
    @DisplayName("given no sprint with given id, when getting sprint report, then sprint not found exception is thrown")
    void shouldThrowSprintNotFoundExceptionWhenSprintDoesNotExist() {
        when(projectAccessService.findAccessibleSprint(NOT_EXISTING_SPRINT_ID)).thenThrow(new SprintNotFoundException());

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

    private void givenEventsOfSprints(List<Integer> sprintIds, SprintIssueEvent... events) {
        given(sprintIssueEventRepository.findAllBySprintIdInOrderByOccurredAtAscIdAsc(sprintIds)).willReturn(List.of(events));
    }

    private static Sprint finishedSprint(Integer id) {
        Sprint sprint = createFinishedSprintEntity(createProjectEntity());
        sprint.setId(id);
        return sprint;
    }

    private static Sprint activeSprint(Integer id, Issue... issues) {
        Sprint sprint = createSprintEntity(createProjectEntity(), TRUE);
        sprint.setId(id);
        sprint.setSprintIssues(new HashSet<>(List.of(issues)));
        return sprint;
    }

    private void givenSprint(Sprint sprint) {
        sprint.setId(SPRINT_ID);
        when(projectAccessService.findAccessibleSprint(SPRINT_ID)).thenReturn(sprint);
    }
}
