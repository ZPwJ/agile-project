package io.github.student.agile.service;

import io.github.student.agile.exception.definition.InvalidDateRangeException;
import io.github.student.agile.exception.definition.NullIdentifierException;
import io.github.student.agile.exception.definition.ProjectNotFoundException;
import io.github.student.agile.exception.definition.SprintSnapshotNotFoundException;
import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.IssueStatus;
import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.domain.SprintIssueSnapshot;
import io.github.student.agile.resource.dto.ProjectSprintComparisonDTO;
import io.github.student.agile.resource.dto.SprintComparisonItemDTO;
import io.github.student.agile.resource.repository.IssueRepository;
import io.github.student.agile.resource.repository.ProjectRepository;
import io.github.student.agile.resource.repository.SprintIssueSnapshotRepository;
import io.github.student.agile.resource.repository.SprintRepository;
import io.github.student.agile.resource.service.SprintComparisonServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Optional;

import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.DONE;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.IN_PROGRESS;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SprintComparisonServiceTest {

    private static final Clock FIXED_CLOCK = Clock.fixed(
            Instant.parse("2026-12-10T12:00:00Z"),
            ZoneOffset.UTC
    );

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private SprintRepository sprintRepository;

    @Mock
    private IssueRepository issueRepository;

    @Mock
    private SprintIssueSnapshotRepository sprintIssueSnapshotRepository;

    private SprintComparisonServiceImpl sprintComparisonService;
    private Project project;

    @BeforeEach
    void setUp() {
        sprintComparisonService = new SprintComparisonServiceImpl(
                projectRepository,
                sprintRepository,
                issueRepository,
                sprintIssueSnapshotRepository,
                FIXED_CLOCK
        );

        project = Project.builder()
                .id(1)
                .name("Agile Analytics")
                .build();
    }

    @Test
    void throwsNullIdentifierExceptionWhenProjectIdIsNull() {
        assertThrows(NullIdentifierException.class,
                () -> sprintComparisonService.compareProjectSprints(null, null, null));
    }

    @Test
    void throwsInvalidDateRangeExceptionWhenFromIsAfterTo() {
        assertThrows(InvalidDateRangeException.class,
                () -> sprintComparisonService.compareProjectSprints(
                        1,
                        LocalDate.of(2026, 12, 15),
                        LocalDate.of(2026, 12, 10)
                ));
    }

    @Test
    void throwsProjectNotFoundExceptionWhenProjectDoesNotExist() {
        when(projectRepository.findById(99)).thenReturn(Optional.empty());

        assertThrows(ProjectNotFoundException.class,
                () -> sprintComparisonService.compareProjectSprints(99, null, null));
    }

    @Test
    void returnsEmptyListWhenProjectHasNoSprints() {
        when(projectRepository.findById(1)).thenReturn(Optional.of(project));
        when(sprintRepository.findAllByProjectId(1)).thenReturn(List.of());

        ProjectSprintComparisonDTO result = sprintComparisonService.compareProjectSprints(1, null, null);

        assertEquals(1, result.getProjectId());
        assertEquals("Agile Analytics", result.getProjectName());
        assertTrue(result.getSprints().isEmpty());
        verify(sprintIssueSnapshotRepository, never()).findAllBySprintIdIn(anyCollection());
        verify(issueRepository, never()).findAllBySprintIdInWithStatus(anyCollection());
    }

    @Test
    void calculatesMetricsFromSnapshotsAndCurrentIssuesInBatchWithoutNPlusOne() {
        Sprint doneSprint = Sprint.builder()
                .id(10)
                .name("Sprint 1")
                .startDate(ZonedDateTime.parse("2026-11-01T09:00:00Z"))
                .endDate(ZonedDateTime.parse("2026-11-10T18:00:00Z"))
                .active(false)
                .isDone(true)
                .project(project)
                .build();

        Sprint activeSprint = Sprint.builder()
                .id(11)
                .name("Sprint 2")
                .startDate(ZonedDateTime.parse("2026-12-01T09:00:00Z"))
                .endDate(null)
                .active(true)
                .isDone(false)
                .project(project)
                .build();

        Sprint emptyPlannedSprint = Sprint.builder()
                .id(12)
                .name("Sprint 3")
                .startDate(null)
                .endDate(null)
                .active(false)
                .isDone(false)
                .project(project)
                .build();

        when(projectRepository.findById(1)).thenReturn(Optional.of(project));
        when(sprintRepository.findAllByProjectId(1)).thenReturn(List.of(emptyPlannedSprint, activeSprint, doneSprint));

        when(sprintIssueSnapshotRepository.findAllBySprintIdIn(List.of(10))).thenReturn(List.of(
                SprintIssueSnapshot.builder().sprintId(10).issueId(1).estimation(5).completed(true).build(),
                SprintIssueSnapshot.builder().sprintId(10).issueId(2).estimation(null).completed(true).build(),
                SprintIssueSnapshot.builder().sprintId(10).issueId(3).estimation(3).completed(false).build()
        ));

        when(issueRepository.findAllBySprintIdInWithStatus(List.of(11, 12))).thenReturn(List.of(
                Issue.builder().id(101).estimation(8).issueStatus(status(DONE.getStatusID())).sprint(activeSprint).build(),
                Issue.builder().id(102).estimation(null).issueStatus(status(IN_PROGRESS.getStatusID())).sprint(activeSprint).build(),
                Issue.builder().id(103).estimation(2).issueStatus(null).sprint(activeSprint).build()
        ));

        ProjectSprintComparisonDTO result = sprintComparisonService.compareProjectSprints(1, null, null);

        assertEquals(3, result.getSprints().size());

        SprintComparisonItemDTO first = result.getSprints().get(0);
        assertEquals(10, first.getSprintId());
        assertEquals(3, first.getTotalIssues());
        assertEquals(2, first.getCompletedIssues());
        assertEquals(1, first.getUncompletedIssues());
        assertEquals(5, first.getVelocity());
        assertEquals(3, first.getUncompletedEstimateSum());
        assertEquals("STORY_POINTS", first.getEstimationUnit());

        SprintComparisonItemDTO second = result.getSprints().get(1);
        assertEquals(11, second.getSprintId());
        assertEquals(3, second.getTotalIssues());
        assertEquals(1, second.getCompletedIssues());
        assertEquals(2, second.getUncompletedIssues());
        assertEquals(8, second.getVelocity());
        assertEquals(2, second.getUncompletedEstimateSum());

        SprintComparisonItemDTO third = result.getSprints().get(2);
        assertEquals(12, third.getSprintId());
        assertEquals(0, third.getTotalIssues());
        assertEquals(0, third.getCompletedIssues());
        assertEquals(0, third.getUncompletedIssues());
        assertEquals(0, third.getVelocity());
        assertEquals(0, third.getUncompletedEstimateSum());

        verify(sprintIssueSnapshotRepository, times(1)).findAllBySprintIdIn(List.of(10));
        verify(issueRepository, times(1)).findAllBySprintIdInWithStatus(List.of(11, 12));
    }

    @Test
    void throwsSprintSnapshotNotFoundExceptionWhenCompletedSprintHasNoSnapshots() {
        Sprint doneSprint = Sprint.builder()
                .id(10)
                .name("Closed without snapshot")
                .startDate(ZonedDateTime.parse("2026-11-01T09:00:00Z"))
                .endDate(ZonedDateTime.parse("2026-11-05T18:00:00Z"))
                .active(false)
                .isDone(true)
                .project(project)
                .build();

        when(projectRepository.findById(1)).thenReturn(Optional.of(project));
        when(sprintRepository.findAllByProjectId(1)).thenReturn(List.of(doneSprint));
        when(sprintIssueSnapshotRepository.findAllBySprintIdIn(List.of(10))).thenReturn(List.of());

        assertThrows(SprintSnapshotNotFoundException.class,
                () -> sprintComparisonService.compareProjectSprints(1, null, null));
    }

    @Test
    void returnsZeroMetricsWhenCompletedSprintWasFinalizedWithEmptyScope() {
        Sprint emptyClosedSprint = Sprint.builder()
                .id(10)
                .name("Closed with empty scope")
                .startDate(ZonedDateTime.parse("2026-11-01T09:00:00Z"))
                .endDate(ZonedDateTime.parse("2026-11-05T18:00:00Z"))
                .finalSnapshotRecordedAt(ZonedDateTime.parse("2026-11-05T18:00:00Z"))
                .active(false)
                .isDone(true)
                .project(project)
                .build();

        when(projectRepository.findById(1)).thenReturn(Optional.of(project));
        when(sprintRepository.findAllByProjectId(1)).thenReturn(List.of(emptyClosedSprint));
        when(sprintIssueSnapshotRepository.findAllBySprintIdIn(List.of(10))).thenReturn(List.of());

        ProjectSprintComparisonDTO result = sprintComparisonService.compareProjectSprints(1, null, null);

        assertEquals(1, result.getSprints().size());

        SprintComparisonItemDTO item = result.getSprints().get(0);
        assertEquals(10, item.getSprintId());
        assertEquals("Closed with empty scope", item.getSprintName());
        assertEquals(true, item.getIsDone());
        assertEquals(0, item.getTotalIssues());
        assertEquals(0, item.getCompletedIssues());
        assertEquals(0, item.getUncompletedIssues());
        assertEquals(0, item.getVelocity());
        assertEquals(0, item.getUncompletedEstimateSum());
        assertEquals("STORY_POINTS", item.getEstimationUnit());

        verify(sprintIssueSnapshotRepository, times(1)).findAllBySprintIdIn(List.of(10));
        verify(issueRepository, never()).findAllBySprintIdInWithStatus(anyCollection());
    }

    @Test
    void sortsSprintsStablyByStartDateAscNullsLastThenSprintIdAsc() {
        ZonedDateTime sameStart = ZonedDateTime.parse("2026-12-01T09:00:00Z");

        Sprint sNullHighId = Sprint.builder().id(20).name("Null B").startDate(null).active(false).isDone(false).project(project).build();
        Sprint sNullLowId = Sprint.builder().id(15).name("Null A").startDate(null).active(false).isDone(false).project(project).build();
        Sprint sSameHighId = Sprint.builder().id(8).name("Same B").startDate(sameStart).active(false).isDone(false).project(project).build();
        Sprint sSameLowId = Sprint.builder().id(3).name("Same A").startDate(sameStart).active(false).isDone(false).project(project).build();
        Sprint sEarliest = Sprint.builder().id(99).name("Earliest").startDate(ZonedDateTime.parse("2026-11-15T09:00:00Z")).active(false).isDone(false).project(project).build();

        when(projectRepository.findById(1)).thenReturn(Optional.of(project));
        when(sprintRepository.findAllByProjectId(1)).thenReturn(List.of(sNullHighId, sSameHighId, sEarliest, sNullLowId, sSameLowId));
        when(issueRepository.findAllBySprintIdInWithStatus(anyCollection())).thenReturn(List.of());

        ProjectSprintComparisonDTO result = sprintComparisonService.compareProjectSprints(1, null, null);

        List<Integer> orderedIds = result.getSprints().stream()
                .map(SprintComparisonItemDTO::getSprintId)
                .toList();

        assertEquals(List.of(99, 3, 8, 15, 20), orderedIds);
    }

    @Test
    void filtersSprintsByDateRangeOverlapInUtcIncludingActiveSprints() {
        // Before range: ends 2026-11-30 UTC
        Sprint beforeRange = Sprint.builder()
                .id(1)
                .name("Before")
                .startDate(ZonedDateTime.parse("2026-11-20T09:00:00Z"))
                .endDate(ZonedDateTime.parse("2026-11-30T23:59:59Z"))
                .active(false)
                .isDone(false)
                .project(project)
                .build();

        // Timezone boundary: 2026-11-30T23:30:00-02:00 == 2026-12-01T01:30:00Z (overlaps from=2026-12-01)
        Sprint utcBoundaryOverlap = Sprint.builder()
                .id(2)
                .name("UTC overlap")
                .startDate(ZonedDateTime.parse("2026-11-25T10:00:00Z"))
                .endDate(ZonedDateTime.parse("2026-11-30T23:30:00-02:00"))
                .active(false)
                .isDone(false)
                .project(project)
                .build();

        // Active sprint started before range, still running on FIXED_CLOCK (2026-12-10 UTC) -> overlaps
        Sprint activeRunning = Sprint.builder()
                .id(3)
                .name("Active")
                .startDate(ZonedDateTime.parse("2026-11-28T08:00:00Z"))
                .endDate(null)
                .active(true)
                .isDone(false)
                .project(project)
                .build();

        // Inactive sprint without endDate uses startDate (2026-12-05) -> inside range
        Sprint inactiveNoEnd = Sprint.builder()
                .id(4)
                .name("Inactive no end")
                .startDate(ZonedDateTime.parse("2026-12-05T08:00:00Z"))
                .endDate(null)
                .active(false)
                .isDone(false)
                .project(project)
                .build();

        // After range: starts 2026-12-09
        Sprint afterRange = Sprint.builder()
                .id(5)
                .name("After")
                .startDate(ZonedDateTime.parse("2026-12-09T09:00:00Z"))
                .endDate(ZonedDateTime.parse("2026-12-15T18:00:00Z"))
                .active(false)
                .isDone(false)
                .project(project)
                .build();

        // Missing startDate -> excluded when date filter is active
        Sprint withoutStartDate = Sprint.builder()
                .id(6)
                .name("Unscheduled")
                .startDate(null)
                .endDate(null)
                .active(false)
                .isDone(false)
                .project(project)
                .build();

        when(projectRepository.findById(1)).thenReturn(Optional.of(project));
        when(sprintRepository.findAllByProjectId(1)).thenReturn(List.of(
                beforeRange, utcBoundaryOverlap, activeRunning, inactiveNoEnd, afterRange, withoutStartDate
        ));
        when(issueRepository.findAllBySprintIdInWithStatus(anyCollection())).thenReturn(List.of());

        LocalDate from = LocalDate.of(2026, 12, 1);
        LocalDate to = LocalDate.of(2026, 12, 8);
        ProjectSprintComparisonDTO result = sprintComparisonService.compareProjectSprints(1, from, to);

        List<Integer> matchedIds = result.getSprints().stream()
                .map(SprintComparisonItemDTO::getSprintId)
                .toList();

        assertEquals(from, result.getFrom());
        assertEquals(to, result.getTo());
        assertEquals(List.of(2, 3, 4), matchedIds);
    }

    @Test
    void supportsOneSidedDateFiltersAndFutureActiveSprint() {
        Sprint futureActive = Sprint.builder()
                .id(7)
                .name("Future active")
                .startDate(ZonedDateTime.parse("2026-12-20T09:00:00Z"))
                .endDate(null)
                .active(true)
                .isDone(false)
                .project(project)
                .build();

        when(projectRepository.findById(1)).thenReturn(Optional.of(project));
        when(sprintRepository.findAllByProjectId(1)).thenReturn(List.of(futureActive));
        when(issueRepository.findAllBySprintIdInWithStatus(anyCollection())).thenReturn(List.of());

        ProjectSprintComparisonDTO fromOnly = sprintComparisonService.compareProjectSprints(
                1, LocalDate.of(2026, 12, 15), null);
        assertEquals(1, fromOnly.getSprints().size());

        ProjectSprintComparisonDTO toOnly = sprintComparisonService.compareProjectSprints(
                1, null, LocalDate.of(2026, 12, 15));
        assertTrue(toOnly.getSprints().isEmpty());
    }

    private IssueStatus status(Integer id) {
        IssueStatus issueStatus = new IssueStatus();
        issueStatus.setId(id);
        return issueStatus;
    }
}