package io.github.student.agile.analytics;

import io.github.student.agile.analytics.domain.SprintEvent;
import io.github.student.agile.analytics.domain.SprintEventType;
import io.github.student.agile.analytics.dto.BurndownDTO;
import io.github.student.agile.analytics.dto.EstimationUnit;
import io.github.student.agile.analytics.exception.AnalyticsException;
import io.github.student.agile.analytics.repository.SprintEventRepository;
import io.github.student.agile.analytics.service.ProjectAccessGuard;
import io.github.student.agile.analytics.service.SprintChartServiceImpl;
import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.repository.SprintRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SprintChartServiceTest {

    @Mock
    private SprintRepository sprintRepository;

    @Mock
    private SprintEventRepository sprintEventRepository;

    @Mock
    private ProjectAccessGuard projectAccessGuard;

    private Clock clock;
    private SprintChartServiceImpl service;

    private final Instant start = Instant.parse("2026-12-01T08:00:00Z");
    private final Instant day1Completed = Instant.parse("2026-12-01T14:00:00Z");
    private final Instant day2ScopeAdded = Instant.parse("2026-12-02T10:00:00Z");
    private final Instant now = Instant.parse("2026-12-03T12:00:00Z");

    @BeforeEach
    void setUp() {
        clock = Clock.fixed(now, ZoneOffset.UTC);
        service = new SprintChartServiceImpl(sprintRepository, sprintEventRepository, projectAccessGuard, clock);
    }

    @Test
    void getBurndown_normalSprintAndScopeChange_returnsChronologicalNonNegativePoints() {
        Sprint sprint = activeSprint(10, start, now.plusSeconds(86400));
        when(sprintRepository.findById(10)).thenReturn(Optional.of(sprint));

        List<SprintEvent> events = List.of(
                event(1, 10, 101, SprintEventType.ADDED, 5, start),
                event(2, 10, 102, SprintEventType.ADDED, 8, start),
                event(3, 10, 101, SprintEventType.COMPLETED, 5, day1Completed),
                event(4, 10, 103, SprintEventType.ADDED, 3, day2ScopeAdded),
                event(5, 10, 102, SprintEventType.REMOVED, 8, day2ScopeAdded)
        );
        when(sprintEventRepository.findAllBySprintIdOrderByOccurredAtAscIdAsc(10)).thenReturn(events);

        BurndownDTO result = service.getBurndown(10);

        assertEquals(10, result.getSprintId());
        assertEquals(EstimationUnit.STORY_POINTS, result.getUnit());
        assertTrue(result.isHistoryAvailable());
        assertFalse(result.getPoints().isEmpty());

        for (int i = 1; i < result.getPoints().size(); i++) {
            assertFalse(result.getPoints().get(i).getTimestamp().isBefore(result.getPoints().get(i - 1).getTimestamp()));
            assertTrue(result.getPoints().get(i).getRemaining() >= 0);
        }

        // Na starcie: 5 + 8 = 13 pozostałe
        assertEquals(13, result.getPoints().getFirst().getRemaining());
        // Na końcu: ukończone 101 (5), usunięte 102 (8), zostało 103 (3) -> remaining = 3
        assertEquals(3, result.getPoints().getLast().getRemaining());
    }

    @Test
    void getBurndown_sprintWithoutEstimation_returnsZeroRemaining() {
        Sprint sprint = activeSprint(11, start, now.plusSeconds(86400));
        when(sprintRepository.findById(11)).thenReturn(Optional.of(sprint));
        when(sprintEventRepository.findAllBySprintIdOrderByOccurredAtAscIdAsc(11)).thenReturn(List.of(
                event(1, 11, 201, SprintEventType.ADDED, null, start),
                event(2, 11, 202, SprintEventType.ADDED, 0, start)
        ));

        BurndownDTO result = service.getBurndown(11);

        assertTrue(result.isHistoryAvailable());
        assertTrue(result.getPoints().stream().allMatch(point -> point.getRemaining() == 0));
    }

    @Test
    void getBurndown_noHistory_returnsHistoryUnavailableAndEmptyPoints() {
        Sprint sprint = activeSprint(12, start, now.plusSeconds(86400));
        when(sprintRepository.findById(12)).thenReturn(Optional.of(sprint));
        when(sprintEventRepository.findAllBySprintIdOrderByOccurredAtAscIdAsc(12)).thenReturn(List.of());

        BurndownDTO result = service.getBurndown(12);

        assertFalse(result.isHistoryAvailable());
        assertTrue(result.getPoints().isEmpty());
    }

    @Test
    void getBurndown_missingSprint_throwsSprintNotFound() {
        when(sprintRepository.findById(99)).thenReturn(Optional.empty());

        AnalyticsException ex = assertThrows(AnalyticsException.class, () -> service.getBurndown(99));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatus());
        assertEquals("SPRINT_NOT_FOUND", ex.getCode());
    }

    @Test
    void getBurndown_withoutAccess_throwsAccessDenied() {
        Sprint sprint = activeSprint(13, start, now.plusSeconds(86400));
        when(sprintRepository.findById(13)).thenReturn(Optional.of(sprint));
        doThrow(AnalyticsException.accessDenied()).when(projectAccessGuard).ensureMember(sprint.getProject());

        AnalyticsException ex = assertThrows(AnalyticsException.class, () -> service.getBurndown(13));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
        assertEquals("ACCESS_DENIED", ex.getCode());
    }

private Sprint activeSprint(Integer id, Instant startInstant, Instant endInstant) {
        Project project = new Project();
        Sprint sprint = new Sprint();
        sprint.setId(id);
        sprint.setProject(project);
        sprint.setActive(true);
        sprint.setIsDone(false);
        sprint.setStartDate(startInstant.atZone(ZoneOffset.UTC));
        sprint.setEndDate(endInstant.atZone(ZoneOffset.UTC));
        return sprint;
    }

    private SprintEvent event(
            Integer id,
            Integer sprintId,
            Integer issueId,
            SprintEventType type,
            Integer estimation,
            Instant occurredAt
    ) {
        return SprintEvent.builder()
                .id(id)
                .sprintId(sprintId)
                .issueId(issueId)
                .type(type)
                .estimation(estimation)
                .occurredAt(occurredAt)
                .build();
    }
}