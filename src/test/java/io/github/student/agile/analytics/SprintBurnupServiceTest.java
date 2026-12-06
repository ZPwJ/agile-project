package io.github.student.agile.analytics;

import io.github.student.agile.analytics.domain.SprintEvent;
import io.github.student.agile.analytics.domain.SprintEventType;
import io.github.student.agile.analytics.dto.BurnupDTO;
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
class SprintBurnupServiceTest {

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
    private final Instant day2ScopeChange = Instant.parse("2026-12-02T10:00:00Z");
    private final Instant now = Instant.parse("2026-12-03T12:00:00Z");

    @BeforeEach
    void setUp() {
        clock = Clock.fixed(now, ZoneOffset.UTC);
        service = new SprintChartServiceImpl(sprintRepository, sprintEventRepository, projectAccessGuard, clock);
    }

    @Test
    void getBurnup_scopeChangesAndCompletion_returnsChronologicalCumulativePoints() {
        Sprint sprint = activeSprint(20, start, now.plusSeconds(86400));
        when(sprintRepository.findById(20)).thenReturn(Optional.of(sprint));

        List<SprintEvent> events = List.of(
                event(1, 20, 101, SprintEventType.ADDED, 5, start),
                event(2, 20, 102, SprintEventType.ADDED, 3, start),
                event(3, 20, 101, SprintEventType.COMPLETED, 5, day1Completed),
                event(4, 20, 103, SprintEventType.ADDED, 4, day2ScopeChange),
                event(5, 20, 102, SprintEventType.REMOVED, 3, day2ScopeChange)
        );
        when(sprintEventRepository.findAllBySprintIdOrderByOccurredAtAscIdAsc(20)).thenReturn(events);

        BurnupDTO result = service.getBurnup(20);

        assertEquals(20, result.getSprintId());
        assertEquals(EstimationUnit.STORY_POINTS, result.getUnit());
        assertTrue(result.isHistoryAvailable());
        assertFalse(result.getPoints().isEmpty());

        for (int i = 1; i < result.getPoints().size(); i++) {
            assertFalse(result.getPoints().get(i).getTimestamp().isBefore(result.getPoints().get(i - 1).getTimestamp()));
        }

    
        assertEquals(8, result.getPoints().getFirst().getTotalScope());
        assertEquals(0, result.getPoints().getFirst().getCompleted());

        
        assertEquals(9, result.getPoints().getLast().getTotalScope());
        assertEquals(5, result.getPoints().getLast().getCompleted());
    }

    @Test
    void getBurnup_noHistory_returnsHistoryUnavailableAndEmptyPoints() {
        Sprint sprint = activeSprint(21, start, now.plusSeconds(86400));
        when(sprintRepository.findById(21)).thenReturn(Optional.of(sprint));
        when(sprintEventRepository.findAllBySprintIdOrderByOccurredAtAscIdAsc(21)).thenReturn(List.of());

        BurnupDTO result = service.getBurnup(21);

        assertFalse(result.isHistoryAvailable());
        assertTrue(result.getPoints().isEmpty());
    }

    @Test
    void getBurnup_missingSprint_throwsSprintNotFound() {
        when(sprintRepository.findById(999)).thenReturn(Optional.empty());

        AnalyticsException ex = assertThrows(AnalyticsException.class, () -> service.getBurnup(999));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatus());
        assertEquals("SPRINT_NOT_FOUND", ex.getCode());
    }

    @Test
    void getBurnup_withoutAccess_throwsAccessDenied() {
        Sprint sprint = activeSprint(22, start, now.plusSeconds(86400));
        when(sprintRepository.findById(22)).thenReturn(Optional.of(sprint));
        doThrow(AnalyticsException.accessDenied()).when(projectAccessGuard).ensureMember(sprint.getProject());

        AnalyticsException ex = assertThrows(AnalyticsException.class, () -> service.getBurnup(22));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
        assertEquals("ACCESS_DENIED", ex.getCode());
    }
    @Test
    void getBurnup_estimationChanged_updatesTotalScopeAndCompleted() {
        Sprint sprint = activeSprint(23, start, now.plusSeconds(86400));
        when(sprintRepository.findById(23)).thenReturn(Optional.of(sprint));

        List<SprintEvent> events = List.of(
                event(1, 23, 401, SprintEventType.ADDED, 5, start),
                event(2, 23, 401, SprintEventType.ESTIMATION_CHANGED, 8, day1Completed),
                event(3, 23, 401, SprintEventType.COMPLETED, 8, day2ScopeChange)
        );
        when(sprintEventRepository.findAllBySprintIdOrderByOccurredAtAscIdAsc(23)).thenReturn(events);

        BurnupDTO result = service.getBurnup(23);

        assertTrue(result.isHistoryAvailable());
        assertEquals(5, result.getPoints().getFirst().getTotalScope());
        assertEquals(0, result.getPoints().getFirst().getCompleted());
        assertEquals(8, result.getPoints().getLast().getTotalScope());
        assertEquals(8, result.getPoints().getLast().getCompleted());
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