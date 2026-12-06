package io.github.student.agile.analytics;

import io.github.student.agile.exception.definition.InvalidRequestException;
import io.github.student.agile.exception.definition.NullIdentifierException;
import io.github.student.agile.exception.definition.ResourceNotFoundException;
import io.github.student.agile.resource.analytics.SprintComparisonServiceImpl;
import io.github.student.agile.resource.analytics.SprintIssueState;
import io.github.student.agile.resource.analytics.SprintIssueStateRow;
import io.github.student.agile.resource.analytics.SprintMetricsCalculator;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.domain.SprintIssueEvent;
import io.github.student.agile.resource.domain.dictionary.SprintEventType;
import io.github.student.agile.resource.dto.analytics.SprintComparisonRowDTO;
import io.github.student.agile.resource.dto.analytics.SprintMetrics;
import io.github.student.agile.resource.repository.IssueRepository;
import io.github.student.agile.resource.repository.ProjectRepository;
import io.github.student.agile.resource.repository.SprintIssueEventRepository;
import io.github.student.agile.resource.repository.SprintRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;

import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.stream.IntStream;

import static io.github.student.agile.exception.dictionary.ExceptionMessages.PROJECT_DOES_NOT_EXISTS;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.SPRINT_DATE_RANGE_INVALID;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.DONE;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.TO_DO;
import static io.github.student.agile.resource.domain.dictionary.SprintEventType.ADDED;
import static io.github.student.agile.resource.domain.dictionary.SprintEventType.COMPLETED;
import static io.github.student.agile.resource.domain.dictionary.SprintEventType.SCOPE_AT_START;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * Unit tests of {@link SprintComparisonServiceImpl}: repositories and the metrics calculator are mocked,
 * so the tests check what is loaded, how often, what the calculator receives and how rows are built and ordered.
 */
class SprintComparisonServiceImplTest {

    private static final int PROJECT_ID = 3;
    private static final int UNKNOWN_PROJECT_ID = 999;
    private static final ZonedDateTime DAY_1 = ZonedDateTime.parse("2026-11-02T09:00:00Z");
    private static final ZonedDateTime DAY_2 = DAY_1.plusDays(14);
    private static final ZonedDateTime DAY_3 = DAY_1.plusDays(28);
    private static final SprintMetrics NO_ISSUES = SprintMetrics.builder().build();

    private ProjectRepository projectRepository;
    private SprintRepository sprintRepository;
    private SprintIssueEventRepository eventRepository;
    private IssueRepository issueRepository;
    private SprintMetricsCalculator metricsCalculator;
    private SprintComparisonServiceImpl service;

    @BeforeEach
    void setUp() {
        projectRepository = mock(ProjectRepository.class);
        sprintRepository = mock(SprintRepository.class);
        eventRepository = mock(SprintIssueEventRepository.class);
        issueRepository = mock(IssueRepository.class);
        metricsCalculator = mock(SprintMetricsCalculator.class);
        service = new SprintComparisonServiceImpl(projectRepository, sprintRepository, eventRepository,
                issueRepository, metricsCalculator);

        when(projectRepository.existsById(PROJECT_ID)).thenReturn(true);
        when(metricsCalculator.calculate(any(), anyList(), anyList())).thenReturn(NO_ISSUES);
    }

    @Test
    void nonExistingProject_throwsResourceNotFound_andLoadsNothingElse() {
        assertThatThrownBy(() -> service.getProjectSprints(UNKNOWN_PROJECT_ID, null, null))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage(PROJECT_DOES_NOT_EXISTS);

        verifyNoInteractions(sprintRepository, eventRepository, issueRepository, metricsCalculator);
    }

    @Test
    void nullProjectId_throwsNullIdentifier() {
        assertThatThrownBy(() -> service.getProjectSprints(null, null, null))
                .isInstanceOf(NullIdentifierException.class);

        verifyNoInteractions(projectRepository, sprintRepository, eventRepository, issueRepository, metricsCalculator);
    }

    @Test
    void fromAfterTo_throwsInvalidRequest_beforeAnyQuery() {
        LocalDate from = LocalDate.parse("2026-11-30");
        LocalDate to = LocalDate.parse("2026-11-01");

        assertThatThrownBy(() -> service.getProjectSprints(PROJECT_ID, from, to))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessage(SPRINT_DATE_RANGE_INVALID);

        verifyNoInteractions(projectRepository, sprintRepository, eventRepository, issueRepository, metricsCalculator);
    }

    @Test
    void fromAfterTo_isRejectedEvenForNonExistingProject() {
        // the range is validated before the project existence, so the client gets 400, not 404
        LocalDate from = LocalDate.parse("2026-11-30");
        LocalDate to = LocalDate.parse("2026-11-01");

        assertThatThrownBy(() -> service.getProjectSprints(UNKNOWN_PROJECT_ID, from, to))
                .isInstanceOf(InvalidRequestException.class);
    }

    @Test
    void nonExistingProject_withDateRange_throwsResourceNotFound() {
        LocalDate day = LocalDate.parse("2026-11-10");

        assertThatThrownBy(() -> service.getProjectSprints(UNKNOWN_PROJECT_ID, day, day))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage(PROJECT_DOES_NOT_EXISTS);

        verifyNoInteractions(sprintRepository, eventRepository, issueRepository, metricsCalculator);
    }

    @Test
    void dateRange_filtersSprintsBeforeLoadingEventsAndCalculatingMetrics() {
        // given: DAY_1 = 2026-11-02, DAY_2 = 2026-11-16, DAY_3 = 2026-11-30; range 2026-11-10 – 2026-11-20
        Sprint endedBeforeRange = sprint(10, "Ended before", DAY_1.minusDays(14), null, DAY_1);
        Sprint overlappingStart = sprint(11, "Overlaps start", DAY_1, null, DAY_2);
        Sprint ongoing = sprint(12, "Ongoing", DAY_2, null, null);
        Sprint startedAfterRange = sprint(13, "Started after", DAY_3, null, null);
        stubSprints(startedAfterRange, ongoing, endedBeforeRange, overlappingStart);

        // when
        List<SprintComparisonRowDTO> rows = service.getProjectSprints(PROJECT_ID,
                LocalDate.parse("2026-11-10"), LocalDate.parse("2026-11-20"));

        // then: only included sprints, in the usual order; excluded ones are neither loaded nor calculated
        assertThat(rows).extracting(SprintComparisonRowDTO::sprintId).containsExactly(11, 12);
        assertThat(capturedEventSprintIds()).containsExactlyInAnyOrder(11, 12);
        verify(metricsCalculator).calculate(eq(overlappingStart), anyList(), anyList());
        verify(metricsCalculator).calculate(eq(ongoing), anyList(), anyList());
        verifyNoMoreInteractions(metricsCalculator);
    }

    @Test
    void dateRangeExcludingEverySprint_returnsEmptyList_withoutLoadingEventsOrIssues() {
        stubSprints(sprint(10, "Sprint 1", DAY_1, null, DAY_2), sprint(11, "Sprint 2", DAY_2, null, null));

        List<SprintComparisonRowDTO> rows = service.getProjectSprints(PROJECT_ID, null, LocalDate.parse("2026-11-01"));

        assertThat(rows).isEmpty();
        verifyNoInteractions(eventRepository, issueRepository, metricsCalculator);
    }

    @Test
    void projectWithoutSprints_returnsEmptyList_withoutLoadingEventsOrIssues() {
        assertThat(service.getProjectSprints(PROJECT_ID, null, null)).isEmpty();

        verifyNoInteractions(eventRepository, issueRepository, metricsCalculator);
    }

    @Test
    void onlySprintsOfRequestedProjectAreLoaded_andRowsAreMappedFromSprintAndMetrics() {
        // given
        Sprint finished = sprint(10, "Sprint 1", DAY_1, DAY_1.minusDays(1), DAY_2);
        Sprint active = sprint(11, "Sprint 2", DAY_2, DAY_2, null);
        stubSprints(finished, active);
        when(metricsCalculator.calculate(eq(finished), anyList(), anyList())).thenReturn(metrics(4, 1, 13));
        when(metricsCalculator.calculate(eq(active), anyList(), anyList())).thenReturn(metrics(2, 3, 5));

        // when
        List<SprintComparisonRowDTO> rows = service.getProjectSprints(PROJECT_ID, null, null);

        // then: only started sprints of the project are queried, and events only for these sprints
        verify(sprintRepository).findAllByProjectIdAndStartedAtIsNotNull(PROJECT_ID);
        verifyNoMoreInteractions(sprintRepository);
        assertThat(capturedEventSprintIds()).containsExactlyInAnyOrder(10, 11);

        assertThat(rows).containsExactly(
                SprintComparisonRowDTO.builder()
                        .projectId(PROJECT_ID).sprintId(10).sprintName("Sprint 1")
                        .startDate(DAY_1).endDate(DAY_2)
                        .completedIssueCount(4).uncompletedIssueCount(1).velocity(13)
                        .build(),
                SprintComparisonRowDTO.builder()
                        .projectId(PROJECT_ID).sprintId(11).sprintName("Sprint 2")
                        .startDate(DAY_2).endDate(null)
                        .completedIssueCount(2).uncompletedIssueCount(3).velocity(5)
                        .build());
    }

    @Test
    void startDateOfRow_isActualStart_notPlannedStart() {
        stubSprints(sprint(10, "Started late", DAY_2, DAY_1, null), sprint(11, "Started early", DAY_3, DAY_3.plusDays(1), null));

        List<SprintComparisonRowDTO> rows = service.getProjectSprints(PROJECT_ID, null, null);

        assertThat(rows).extracting(SprintComparisonRowDTO::startDate).containsExactly(DAY_2, DAY_3);
    }

    @Test
    void rowsAreOrderedByActualStart_thenPlannedStart_thenId_withMissingPlannedStartLast() {
        // given: started sprints returned by the repository in a random order
        stubSprints(
                sprint(7, "started on day 3", DAY_3, null, null),
                sprint(4, "started on day 2, planned later", DAY_2, DAY_2, null),
                sprint(5, "started on day 2, not planned", DAY_2, null, null),
                sprint(6, "started on day 2, planned earlier", DAY_2, DAY_1, null),
                sprint(9, "started on day 1, tie, higher id", DAY_1, DAY_1, DAY_2),
                sprint(2, "started on day 1, tie, lower id", DAY_1, DAY_1, DAY_2));

        // when
        List<SprintComparisonRowDTO> rows = service.getProjectSprints(PROJECT_ID, null, null);

        // then
        assertThat(rows).extracting(SprintComparisonRowDTO::sprintId).containsExactly(2, 9, 6, 4, 5, 7);
    }

    @Test
    void sprintWithoutCompletedIssues_isIncludedWithZeroVelocity() {
        Sprint sprint = sprint(10, "Nothing done", DAY_1, DAY_1, DAY_2);
        stubSprints(sprint);
        when(metricsCalculator.calculate(eq(sprint), anyList(), anyList())).thenReturn(metrics(0, 3, 0));

        List<SprintComparisonRowDTO> rows = service.getProjectSprints(PROJECT_ID, null, null);

        assertThat(rows).singleElement().satisfies(row -> {
            assertThat(row.sprintId()).isEqualTo(10);
            assertThat(row.completedIssueCount()).isZero();
            assertThat(row.uncompletedIssueCount()).isEqualTo(3);
            assertThat(row.velocity()).isZero();
        });
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 3, 20})
    void eventsAndIssueStatesAreLoadedWithAtMostOneQueryEach_independentOfNumberOfSprints(int sprintCount) {
        // given: no sprint has history, so the current issues are needed for every sprint
        stubSprints(IntStream.rangeClosed(1, sprintCount)
                .mapToObj(id -> sprint(id, "Sprint " + id, DAY_1.plusDays(id), null, null))
                .toArray(Sprint[]::new));

        // when
        List<SprintComparisonRowDTO> rows = service.getProjectSprints(PROJECT_ID, null, null);

        // then
        assertThat(rows).hasSize(sprintCount);
        verify(eventRepository, times(1)).findAllBySprintIdInOrderBySprintIdAscOccurredAtAscIdAsc(anyCollection());
        verify(issueRepository, times(1)).findStatesBySprintIdIn(anyCollection());
        verifyNoMoreInteractions(eventRepository, issueRepository);
        verify(metricsCalculator, times(sprintCount)).calculate(any(), anyList(), anyList());
    }

    @Test
    void eventsArePassedToCalculatorGroupedBySprint_inChronologicalOrder() {
        // given
        Sprint first = sprint(10, "Sprint 1", DAY_1, null, DAY_2);
        Sprint second = sprint(11, "Sprint 2", DAY_2, null, null);
        stubSprints(first, second);
        SprintIssueEvent firstStart = event(first, 1, SCOPE_AT_START, DAY_1);
        SprintIssueEvent firstDone = event(first, 1, COMPLETED, DAY_1.plusDays(2));
        SprintIssueEvent secondStart = event(second, 2, SCOPE_AT_START, DAY_2);
        SprintIssueEvent secondAdded = event(second, 3, ADDED, DAY_2.plusHours(1));
        when(eventRepository.findAllBySprintIdInOrderBySprintIdAscOccurredAtAscIdAsc(anyCollection()))
                .thenReturn(List.of(firstStart, firstDone, secondStart, secondAdded));

        // when
        service.getProjectSprints(PROJECT_ID, null, null);

        // then: both sprints have history, so no current issues are loaded or passed
        verify(metricsCalculator).calculate(first, List.of(), List.of(firstStart, firstDone));
        verify(metricsCalculator).calculate(second, List.of(), List.of(secondStart, secondAdded));
        verifyNoInteractions(issueRepository);
    }

    @Test
    void currentIssuesAreLoadedOnlyForSprintsWithoutHistory_andPassedToTheirSprint() {
        // given: 10 has history; 11 has only a later event (start not recorded);
        // 12 has no events at all (started before events were recorded)
        Sprint withHistory = sprint(10, "With history", DAY_1, null, DAY_2);
        Sprint partialHistory = sprint(11, "Partial history", DAY_2, null, DAY_3);
        Sprint noEvents = sprint(12, "No events", DAY_3, null, null);
        stubSprints(withHistory, partialHistory, noEvents);

        SprintIssueEvent start = event(withHistory, 1, SCOPE_AT_START, DAY_1);
        SprintIssueEvent laterEvent = event(partialHistory, 2, COMPLETED, DAY_2.plusDays(1));
        when(eventRepository.findAllBySprintIdInOrderBySprintIdAscOccurredAtAscIdAsc(anyCollection()))
                .thenReturn(List.of(start, laterEvent));
        when(issueRepository.findStatesBySprintIdIn(anyCollection())).thenReturn(List.of(
                new SprintIssueStateRow(11, DONE.getStatusID(), 3),
                new SprintIssueStateRow(12, TO_DO.getStatusID(), null),
                new SprintIssueStateRow(11, TO_DO.getStatusID(), 5)));

        // when
        service.getProjectSprints(PROJECT_ID, null, null);

        // then
        @SuppressWarnings("unchecked")
        ArgumentCaptor<Collection<Integer>> sprintIds = ArgumentCaptor.forClass(Collection.class);
        verify(issueRepository).findStatesBySprintIdIn(sprintIds.capture());
        assertThat(sprintIds.getValue()).containsExactlyInAnyOrder(11, 12);

        verify(metricsCalculator).calculate(withHistory, List.of(), List.of(start));
        verify(metricsCalculator).calculate(partialHistory, List.of(
                new SprintIssueState(DONE.getStatusID(), 3),
                new SprintIssueState(TO_DO.getStatusID(), 5)), List.of(laterEvent));
        verify(metricsCalculator).calculate(noEvents,
                List.of(new SprintIssueState(TO_DO.getStatusID(), null)), List.of());
    }

    private void stubSprints(Sprint... sprints) {
        when(sprintRepository.findAllByProjectIdAndStartedAtIsNotNull(PROJECT_ID))
                .thenReturn(new ArrayList<>(List.of(sprints)));
    }

    private Collection<Integer> capturedEventSprintIds() {
        @SuppressWarnings("unchecked")
        ArgumentCaptor<Collection<Integer>> captor = ArgumentCaptor.forClass(Collection.class);
        verify(eventRepository).findAllBySprintIdInOrderBySprintIdAscOccurredAtAscIdAsc(captor.capture());
        return captor.getValue();
    }

    private static Sprint sprint(Integer id, String name, ZonedDateTime startedAt, ZonedDateTime startDate,
                                 ZonedDateTime endDate) {
        return Sprint.builder()
                .id(id)
                .name(name)
                .startedAt(startedAt)
                .startDate(startDate)
                .endDate(endDate)
                .build();
    }

    private static SprintIssueEvent event(Sprint sprint, int issueId, SprintEventType type, ZonedDateTime occurredAt) {
        return SprintIssueEvent.builder()
                .sprint(sprint)
                .issueId(issueId)
                .eventType(type)
                .estimation(1)
                .occurredAt(occurredAt)
                .build();
    }

    private static SprintMetrics metrics(int completed, int uncompleted, int velocity) {
        return SprintMetrics.builder()
                .historyAvailable(true)
                .initialIssueCount(completed + uncompleted)
                .completedIssueCount(completed)
                .uncompletedIssueCount(uncompleted)
                .velocity(velocity)
                .build();
    }
}
