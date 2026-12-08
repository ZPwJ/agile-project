package io.github.student.agile.analytics;

import io.github.student.agile.exception.definition.ResourceNotFoundException;
import io.github.student.agile.resource.analytics.SprintIssueState;
import io.github.student.agile.resource.analytics.SprintMetricsCalculatorImpl;
import io.github.student.agile.resource.analytics.SprintReportServiceImpl;
import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.domain.SprintIssueEvent;
import io.github.student.agile.resource.domain.dictionary.SprintEventType;
import io.github.student.agile.resource.dto.analytics.SprintReportDTO;
import io.github.student.agile.resource.repository.IssueRepository;
import io.github.student.agile.resource.repository.SprintIssueEventRepository;
import io.github.student.agile.resource.repository.SprintRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static io.github.student.agile.exception.dictionary.ExceptionMessages.SPRINT_DOES_NOT_EXISTS;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.DONE;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.IN_PROGRESS;
import static io.github.student.agile.resource.domain.dictionary.SprintEventType.ADDED;
import static io.github.student.agile.resource.domain.dictionary.SprintEventType.COMPLETED;
import static io.github.student.agile.resource.domain.dictionary.SprintEventType.SCOPE_AT_START;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Unit tests of {@link SprintReportServiceImpl}: repositories are mocked, the metrics calculator is the real one,
 * so the tests check what is loaded and how the result is mapped to the report.
 */
class SprintReportServiceImplTest {

    private static final int SPRINT_ID = 7;
    private static final int PROJECT_ID = 3;
    private static final ZonedDateTime STARTED_AT = ZonedDateTime.parse("2026-11-02T09:00:00Z");
    private static final ZonedDateTime ENDED_AT = ZonedDateTime.parse("2026-11-16T17:00:00Z");

    private SprintRepository sprintRepository;
    private SprintIssueEventRepository eventRepository;
    private IssueRepository issueRepository;
    private SprintReportServiceImpl service;

    private Sprint sprint;
    private final List<SprintIssueEvent> events = new ArrayList<>();

    @BeforeEach
    void setUp() {
        sprintRepository = mock(SprintRepository.class);
        eventRepository = mock(SprintIssueEventRepository.class);
        issueRepository = mock(IssueRepository.class);
        service = new SprintReportServiceImpl(sprintRepository, eventRepository, issueRepository,
                new SprintMetricsCalculatorImpl());

        sprint = Sprint.builder()
                .id(SPRINT_ID)
                .name("Sprint 7")
                .project(Project.builder().id(PROJECT_ID).build())
                .startDate(STARTED_AT.minusDays(1))
                .startedAt(STARTED_AT)
                .endDate(ENDED_AT)
                .build();
        when(sprintRepository.findById(SPRINT_ID)).thenReturn(Optional.of(sprint));
        when(eventRepository.findAllBySprintIdOrderByOccurredAtAscIdAsc(SPRINT_ID)).thenReturn(events);
    }

    @Test
    void sprintWithHistory_reportIsCalculatedFromEventsWithoutLoadingIssues() {
        // given: A (3 SP), B (5 SP), C (no estimation) at start; D (2 SP) added; A and D completed
        event(1, SCOPE_AT_START, 3, 0);
        event(2, SCOPE_AT_START, 5, 0);
        event(3, SCOPE_AT_START, null, 0);
        event(4, ADDED, 2, 1);
        event(1, COMPLETED, 3, 2);
        event(4, COMPLETED, 2, 3);

        // when
        SprintReportDTO report = service.getSprintReport(SPRINT_ID);

        // then
        assertEquals(SPRINT_ID, report.sprintId());
        assertEquals("Sprint 7", report.sprintName());
        assertEquals(PROJECT_ID, report.projectId());
        assertEquals(STARTED_AT, report.startDate(), "the actual start is reported, not the planned one");
        assertEquals(ENDED_AT, report.endDate());
        assertTrue(report.historyAvailable());
        assertEquals(3, report.initialIssueCount());
        assertEquals(2, report.completedIssueCount());
        assertEquals(2, report.uncompletedIssueCount());
        assertEquals(5, report.velocity());
        assertEquals(5, report.uncompletedEstimation());
        assertEquals("STORY_POINTS", report.unit());
        verifyNoInteractions(issueRepository);
    }

    @Test
    void sprintWithoutHistory_reportIsCalculatedFromCurrentIssuesWithUnknownInitialCount() {
        // given: started before events were recorded, only a later event exists
        event(10, COMPLETED, 3, 1);
        when(issueRepository.findStatesBySprintId(SPRINT_ID)).thenReturn(List.of(
                new SprintIssueState(DONE.getStatusID(), 3),
                new SprintIssueState(IN_PROGRESS.getStatusID(), 5),
                new SprintIssueState(IN_PROGRESS.getStatusID(), null),
                new SprintIssueState(null, 2)));

        // when
        SprintReportDTO report = service.getSprintReport(SPRINT_ID);

        // then
        assertFalse(report.historyAvailable());
        assertNull(report.initialIssueCount());
        assertEquals(1, report.completedIssueCount());
        assertEquals(3, report.uncompletedIssueCount(), "an issue without a status is not completed");
        assertEquals(3, report.velocity());
        assertEquals(7, report.uncompletedEstimation(), "an issue without an estimation adds 0 points");
        assertEquals("STORY_POINTS", report.unit());
        verify(issueRepository).findStatesBySprintId(SPRINT_ID);
    }

    @Test
    void notStartedSprint_hasNoDatesAndNoHistory() {
        // given
        sprint.setStartedAt(null);
        sprint.setEndDate(null);
        when(issueRepository.findStatesBySprintId(SPRINT_ID))
                .thenReturn(List.of(new SprintIssueState(IN_PROGRESS.getStatusID(), 8)));

        // when
        SprintReportDTO report = service.getSprintReport(SPRINT_ID);

        // then
        assertNull(report.startDate());
        assertNull(report.endDate());
        assertFalse(report.historyAvailable());
        assertNull(report.initialIssueCount());
        assertEquals(0, report.completedIssueCount());
        assertEquals(1, report.uncompletedIssueCount());
        assertEquals(0, report.velocity());
        assertEquals(8, report.uncompletedEstimation());
    }

    @Test
    void activeSprint_hasNoEndDate() {
        // given
        sprint.setEndDate(null);
        event(1, SCOPE_AT_START, 3, 0);

        // when
        SprintReportDTO report = service.getSprintReport(SPRINT_ID);

        // then
        assertNull(report.endDate());
        assertTrue(report.historyAvailable());
        assertEquals(1, report.uncompletedIssueCount());
    }

    @Test
    void reportCoversOnlyGivenSprint() {
        // given
        event(1, SCOPE_AT_START, 3, 0);

        // when
        service.getSprintReport(SPRINT_ID);

        // then: only the events of this sprint are loaded
        verify(eventRepository).findAllBySprintIdOrderByOccurredAtAscIdAsc(SPRINT_ID);
        verify(eventRepository, never()).findAllBySprintIdInOrderBySprintIdAscOccurredAtAscIdAsc(any());
    }

    @Test
    void notExistingSprint_throwsResourceNotFound() {
        // given
        when(sprintRepository.findById(999)).thenReturn(Optional.empty());

        // when
        ResourceNotFoundException exception =
                assertThrows(ResourceNotFoundException.class, () -> service.getSprintReport(999));

        // then
        assertEquals(SPRINT_DOES_NOT_EXISTS, exception.getMessage());
        verify(eventRepository, never()).findAllBySprintIdOrderByOccurredAtAscIdAsc(anyInt());
        verifyNoInteractions(issueRepository);
    }

    private void event(int issueId, SprintEventType type, Integer estimation, int dayOfSprint) {
        events.add(SprintIssueEvent.builder()
                .id(events.size() + 1)
                .sprint(sprint)
                .issueId(issueId)
                .eventType(type)
                .estimation(estimation)
                .occurredAt(STARTED_AT.plusDays(dayOfSprint))
                .build());
    }
}
