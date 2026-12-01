package io.github.student.agile.analytics;

import io.github.student.agile.exception.definition.ResourceNotFoundException;
import io.github.student.agile.resource.analytics.SprintChartCalculatorImpl;
import io.github.student.agile.resource.analytics.SprintChartServiceImpl;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.domain.SprintIssueEvent;
import io.github.student.agile.resource.dto.analytics.BurndownPointDTO;
import io.github.student.agile.resource.dto.analytics.BurnupPointDTO;
import io.github.student.agile.resource.dto.analytics.SprintChartDTO;
import io.github.student.agile.resource.repository.SprintIssueEventRepository;
import io.github.student.agile.resource.repository.SprintRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import java.time.Clock;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static io.github.student.agile.analytics.SprintChartSample.ENDED_AT;
import static io.github.student.agile.analytics.SprintChartSample.STARTED_AT;
import static io.github.student.agile.analytics.SprintChartSample.at;
import static io.github.student.agile.analytics.SprintChartSample.event;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.SPRINT_DOES_NOT_EXISTS;
import static io.github.student.agile.resource.domain.dictionary.SprintEventType.ADDED;
import static io.github.student.agile.resource.domain.dictionary.SprintEventType.COMPLETED;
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
 * in {@link SprintChartCalculatorImplTest}). The sample sprint is {@link SprintChartSample}.
 */
class SprintChartServiceImplTest {

    private static final int SPRINT_ID = 7;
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

    // --- burnup ---

    @Test
    void sprintWithHistory_returnsBurnupPoints() {
        events.addAll(SprintChartSample.events(sprint));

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
        addEventsWithoutStart();

        assertNoHistory(service.getBurnup(SPRINT_ID));
    }

    @Test
    void notStartedSprint_returnsEmptyPoints() {
        clearSprintDates();

        assertNoHistory(service.getBurnup(SPRINT_ID));
    }

    @Test
    void notExistingSprint_throwsNotFound() {
        assertNotFound(() -> service.getBurnup(999));
    }

    @Test
    void loadsEventsOfGivenSprintWithOneQuery() {
        events.add(event(sprint, 1, SCOPE_AT_START, 3, STARTED_AT));

        service.getBurnup(SPRINT_ID);

        verifyOneEventsQuery();
    }

    // --- burndown ---

    @Test
    void sprintWithHistory_returnsBurndownPoints() {
        events.addAll(SprintChartSample.events(sprint));

        SprintChartDTO<BurndownPointDTO> chart = service.getBurndown(SPRINT_ID);

        assertEquals(SPRINT_ID, chart.sprintId());
        assertEquals("STORY_POINTS", chart.unit());
        assertTrue(chart.historyAvailable());
        // rises from 8 to 10 because D is added after the start; B is not completed, so it ends at 5
        assertEquals(List.of(
                new BurndownPointDTO(STARTED_AT, 8),
                new BurndownPointDTO(at(3, 0), 10),
                new BurndownPointDTO(at(4, 0), 5),
                new BurndownPointDTO(ENDED_AT, 5)), chart.points());
    }

    @Test
    void sprintWithoutHistory_returnsEmptyBurndownPoints() {
        assertNoHistory(service.getBurndown(SPRINT_ID));
    }

    @Test
    void startNotRecorded_returnsEmptyBurndownPoints() {
        addEventsWithoutStart();

        assertNoHistory(service.getBurndown(SPRINT_ID));
    }

    @Test
    void notStartedSprint_returnsEmptyBurndownPoints() {
        clearSprintDates();

        assertNoHistory(service.getBurndown(SPRINT_ID));
    }

    @Test
    void notExistingSprint_burndownThrowsNotFound() {
        assertNotFound(() -> service.getBurndown(999));
    }

    @Test
    void burndownLoadsEventsOfGivenSprintWithOneQuery() {
        events.add(event(sprint, 1, SCOPE_AT_START, 3, STARTED_AT));

        service.getBurndown(SPRINT_ID);

        verifyOneEventsQuery();
    }

    // --- helpers ---

    private void addEventsWithoutStart() {
        events.addAll(List.of(
                event(sprint, 1, ADDED, 3, at(2, 14)),
                event(sprint, 1, COMPLETED, 3, at(3, 10))));
    }

    private void clearSprintDates() {
        sprint.setStartedAt(null);
        sprint.setEndDate(null);
    }

    private void assertNotFound(Executable call) {
        when(sprintRepository.findById(999)).thenReturn(Optional.empty());

        ResourceNotFoundException exception = assertThrows(ResourceNotFoundException.class, call);

        assertEquals(SPRINT_DOES_NOT_EXISTS, exception.getMessage());
        verifyNoInteractions(eventRepository);
    }

    private void verifyOneEventsQuery() {
        verify(eventRepository).findAllBySprintIdOrderByOccurredAtAscIdAsc(SPRINT_ID);
        verifyNoMoreInteractions(eventRepository);
    }

    private static void assertNoHistory(SprintChartDTO<?> chart) {
        assertEquals(SPRINT_ID, chart.sprintId());
        assertEquals("STORY_POINTS", chart.unit());
        assertFalse(chart.historyAvailable());
        assertEquals(List.of(), chart.points());
    }
}
