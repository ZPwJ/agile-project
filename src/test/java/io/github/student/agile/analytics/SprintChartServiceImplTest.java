package io.github.student.agile.analytics;

import io.github.student.agile.exception.definition.ResourceNotFoundException;
import io.github.student.agile.resource.analytics.SprintChartCalculatorImpl;
import io.github.student.agile.resource.analytics.SprintChartServiceImpl;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.domain.SprintIssueEvent;
import io.github.student.agile.resource.domain.dictionary.SprintEventType;
import io.github.student.agile.resource.dto.analytics.BurnupPointDTO;
import io.github.student.agile.resource.dto.analytics.SprintChartDTO;
import io.github.student.agile.resource.repository.SprintIssueEventRepository;
import io.github.student.agile.resource.repository.SprintRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static io.github.student.agile.exception.dictionary.ExceptionMessages.SPRINT_DOES_NOT_EXISTS;
import static io.github.student.agile.resource.domain.dictionary.SprintEventType.ADDED;
import static io.github.student.agile.resource.domain.dictionary.SprintEventType.COMPLETED;
import static io.github.student.agile.resource.domain.dictionary.SprintEventType.ESTIMATION_CHANGED;
import static io.github.student.agile.resource.domain.dictionary.SprintEventType.SCOPE_AT_START;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * Service tests with mocked repositories and the real chart calculator (calculation rules are covered
 * in {@link SprintChartCalculatorImplTest}).
 */
class SprintChartServiceImplTest {

    private static final int SPRINT_ID = 7;
    // Sample sprint from section 4.2 of docs/sprint-analytics.md: points at start, two UTC midnights and end
    private static final ZonedDateTime STARTED_AT = at(2, 9);
    private static final ZonedDateTime ENDED_AT = at(4, 12);
    private static final ZonedDateTime NOW = at(10, 12);

    private SprintRepository sprintRepository;
    private SprintIssueEventRepository eventRepository;
    private SprintChartServiceImpl service;

    private Sprint sprint;
    private final List<SprintIssueEvent> events = new ArrayList<>();

    @BeforeEach
    void setUp() {
        sprintRepository = mock(SprintRepository.class);
        eventRepository = mock(SprintIssueEventRepository.class);
        service = new SprintChartServiceImpl(sprintRepository, eventRepository,
                new SprintChartCalculatorImpl(Clock.fixed(NOW.toInstant(), ZoneOffset.UTC)));

        sprint = Sprint.builder().id(SPRINT_ID).name("Sprint 7").startedAt(STARTED_AT).endDate(ENDED_AT).build();
        when(sprintRepository.findById(SPRINT_ID)).thenReturn(Optional.of(sprint));
        when(eventRepository.findAllBySprintIdOrderByOccurredAtAscIdAsc(SPRINT_ID)).thenReturn(events);
    }

    @Test
    void sprintWithHistory_returnsBurnupPoints() {
        // A (3), B (5), C (no estimation) at start; D (2) added; A and D completed; A re-estimated after completion
        events.addAll(List.of(
                event(1, SCOPE_AT_START, 3, STARTED_AT),
                event(2, SCOPE_AT_START, 5, STARTED_AT),
                event(3, SCOPE_AT_START, null, STARTED_AT),
                event(4, ADDED, 2, at(2, 14)),
                event(1, COMPLETED, 3, at(3, 10)),
                event(4, COMPLETED, 2, at(3, 15)),
                event(1, ESTIMATION_CHANGED, 8, at(3, 20))));

        SprintChartDTO<BurnupPointDTO> chart = service.getBurnup(SPRINT_ID);

        assertEquals(SPRINT_ID, chart.sprintId());
        assertEquals("STORY_POINTS", chart.unit());
        assertTrue(chart.historyAvailable());
        assertEquals(List.of(
                new BurnupPointDTO(STARTED_AT, 0, 8),
                new BurnupPointDTO(at(3, 0), 0, 10),
                new BurnupPointDTO(at(4, 0), 5, 10),
                new BurnupPointDTO(ENDED_AT, 5, 10)), chart.points());
    }

    @Test
    void sprintWithoutHistory_returnsEmptyPoints() {
        assertNoHistory(service.getBurnup(SPRINT_ID));
    }

    @Test
    void startNotRecorded_returnsEmptyPoints() {
        events.addAll(List.of(
                event(1, ADDED, 3, at(2, 14)),
                event(1, COMPLETED, 3, at(3, 10))));

        assertNoHistory(service.getBurnup(SPRINT_ID));
    }

    @Test
    void notStartedSprint_returnsEmptyPoints() {
        sprint.setStartedAt(null);
        sprint.setEndDate(null);

        assertNoHistory(service.getBurnup(SPRINT_ID));
    }

    @Test
    void notExistingSprint_throwsNotFound() {
        when(sprintRepository.findById(999)).thenReturn(Optional.empty());

        ResourceNotFoundException exception =
                assertThrows(ResourceNotFoundException.class, () -> service.getBurnup(999));

        assertEquals(SPRINT_DOES_NOT_EXISTS, exception.getMessage());
        verifyNoInteractions(eventRepository);
    }

    @Test
    void loadsEventsOfGivenSprintWithOneQuery() {
        events.add(event(1, SCOPE_AT_START, 3, STARTED_AT));

        service.getBurnup(SPRINT_ID);

        verify(eventRepository).findAllBySprintIdOrderByOccurredAtAscIdAsc(SPRINT_ID);
        verifyNoMoreInteractions(eventRepository);
    }

    private static void assertNoHistory(SprintChartDTO<BurnupPointDTO> chart) {
        assertEquals(SPRINT_ID, chart.sprintId());
        assertEquals("STORY_POINTS", chart.unit());
        assertFalse(chart.historyAvailable());
        assertEquals(List.of(), chart.points());
    }

    private static ZonedDateTime at(int dayOfMonth, int hour) {
        return ZonedDateTime.of(2026, 11, dayOfMonth, hour, 0, 0, 0, ZoneOffset.UTC);
    }

    private SprintIssueEvent event(Integer issueId, SprintEventType type, Integer estimation, ZonedDateTime occurredAt) {
        return SprintIssueEvent.builder()
                .sprint(sprint)
                .issueId(issueId)
                .eventType(type)
                .estimation(estimation)
                .occurredAt(occurredAt)
                .build();
    }
}
