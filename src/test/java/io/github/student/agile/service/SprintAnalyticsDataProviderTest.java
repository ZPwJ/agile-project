package io.github.student.agile.service;

import io.github.student.agile.exception.definition.NullIdentifierException;
import io.github.student.agile.exception.definition.SprintNotFoundException;
import io.github.student.agile.exception.definition.SprintSnapshotNotFoundException;
import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.IssueStatus;
import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.domain.SprintIssueSnapshot;
import io.github.student.agile.resource.domain.SprintScopeEvent;
import io.github.student.agile.resource.domain.dictionary.SprintScopeEventType;
import io.github.student.agile.resource.repository.IssueRepository;
import io.github.student.agile.resource.repository.SprintIssueSnapshotRepository;
import io.github.student.agile.resource.repository.SprintRepository;
import io.github.student.agile.resource.repository.SprintScopeEventRepository;
import io.github.student.agile.resource.service.SprintAnalyticsData;
import io.github.student.agile.resource.service.SprintAnalyticsDataProvider;
import io.github.student.agile.resource.service.SprintIssueData;
import io.github.student.agile.resource.service.SprintFinalSnapshotReader;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.ZonedDateTime;
import java.util.List;
import java.util.Optional;

import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.DONE;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.IN_PROGRESS;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SprintAnalyticsDataProviderTest {

    private static final ZonedDateTime COMPLETED_AT = ZonedDateTime.parse("2026-12-03T12:00:00Z");

    @Mock
    private SprintRepository sprintRepository;

    @Mock
    private IssueRepository issueRepository;

    @Mock
    private SprintIssueSnapshotRepository sprintIssueSnapshotRepository;

    @Mock
    private SprintScopeEventRepository sprintScopeEventRepository;

    private SprintAnalyticsDataProvider provider;

    private Sprint sprint;

    @BeforeEach
    void setUp() {
        provider = new SprintAnalyticsDataProvider(
                sprintRepository,
                issueRepository,
                new SprintFinalSnapshotReader(sprintIssueSnapshotRepository),
                sprintScopeEventRepository
        );

        sprint = Sprint.builder()
                .id(20)
                .name("Sprint 1")
                .active(true)
                .isDone(false)
                .startDate(ZonedDateTime.parse("2026-12-01T09:00:00Z"))
                .project(Project.builder().id(10).name("Test Project").build())
                .build();
    }

    @Test
    void returnsCurrentIssuesForActiveSprint() {
        Issue done = Issue.builder()
                .id(1)
                .estimation(5)
                .issueStatus(status(DONE.getStatusID()))
                .completedAt(COMPLETED_AT)
                .build();
        Issue inProgress = Issue.builder()
                .id(2)
                .estimation(null)
                .issueStatus(status(IN_PROGRESS.getStatusID()))
                .build();

        when(sprintRepository.findById(20)).thenReturn(Optional.of(sprint));
        when(issueRepository.findAllBySprint(sprint)).thenReturn(List.of(done, inProgress));
        when(sprintScopeEventRepository.findAllBySprintIdOrderByOccurredAtAscIdAsc(20)).thenReturn(List.of());

        SprintAnalyticsData result = provider.getSprintAnalyticsData(20);

        assertSame(sprint, result.sprint());
        assertEquals(List.of(
                new SprintIssueData(1, 5, true, COMPLETED_AT),
                new SprintIssueData(2, 0, false, null)
        ), result.issues());
        verify(sprintIssueSnapshotRepository, never()).findAllBySprintIdOrderByIssueIdAsc(any());
    }

    @Test
    void returnsSnapshotIssuesForFinishedSprint() {
        sprint.setActive(false);
        sprint.setIsDone(true);
        SprintIssueSnapshot completed = SprintIssueSnapshot.builder()
                .sprintId(20)
                .issueId(1)
                .estimation(8)
                .completed(true)
                .completedAt(COMPLETED_AT)
                .build();
        SprintIssueSnapshot uncompleted = SprintIssueSnapshot.builder()
                .sprintId(20)
                .issueId(2)
                .estimation(null)
                .completed(false)
                .build();

        when(sprintRepository.findById(20)).thenReturn(Optional.of(sprint));
        when(sprintIssueSnapshotRepository.findAllBySprintIdOrderByIssueIdAsc(20)).thenReturn(List.of(completed, uncompleted));
        when(sprintScopeEventRepository.findAllBySprintIdOrderByOccurredAtAscIdAsc(20)).thenReturn(List.of());

        SprintAnalyticsData result = provider.getSprintAnalyticsData(20);

        assertEquals(List.of(
                new SprintIssueData(1, 8, true, COMPLETED_AT),
                new SprintIssueData(2, 0, false, null)
        ), result.issues());
        verify(issueRepository, never()).findAllBySprint(any());
    }

    @Test
    void returnsScopeEventsOfSprint() {
        SprintScopeEvent startEvent = SprintScopeEvent.builder()
                .sprintId(20)
                .issueId(1)
                .type(SprintScopeEventType.START)
                .estimation(5)
                .occurredAt(ZonedDateTime.parse("2026-12-01T09:00:00Z"))
                .build();

        when(sprintRepository.findById(20)).thenReturn(Optional.of(sprint));
        when(issueRepository.findAllBySprint(sprint)).thenReturn(List.of());
        when(sprintScopeEventRepository.findAllBySprintIdOrderByOccurredAtAscIdAsc(20)).thenReturn(List.of(startEvent));

        SprintAnalyticsData result = provider.getSprintAnalyticsData(20);

        assertEquals(List.of(startEvent), result.scopeEvents());
    }

    @Test
    void issueWithoutStatusIsNotCompleted() {
        Issue withoutStatus = Issue.builder()
                .id(3)
                .estimation(2)
                .build();

        when(sprintRepository.findById(20)).thenReturn(Optional.of(sprint));
        when(issueRepository.findAllBySprint(sprint)).thenReturn(List.of(withoutStatus));
        when(sprintScopeEventRepository.findAllBySprintIdOrderByOccurredAtAscIdAsc(20)).thenReturn(List.of());

        SprintIssueData result = provider.getSprintAnalyticsData(20).issues().getFirst();

        assertFalse(result.completed());
        assertNull(result.completedAt());
        assertEquals(2, result.estimation());
    }

    @Test
    void throwsSprintSnapshotNotFoundForFinishedSprintWithoutSnapshot() {
        sprint.setActive(false);
        sprint.setIsDone(true);

        when(sprintRepository.findById(20)).thenReturn(Optional.of(sprint));
        when(sprintIssueSnapshotRepository.findAllBySprintIdOrderByIssueIdAsc(20)).thenReturn(List.of());

        assertThrows(SprintSnapshotNotFoundException.class, () -> provider.getSprintAnalyticsData(20));
    }

    @Test
    void throwsSprintNotFoundWhenSprintDoesNotExist() {
        when(sprintRepository.findById(99)).thenReturn(Optional.empty());

        assertThrows(SprintNotFoundException.class, () -> provider.getSprintAnalyticsData(99));
    }

    @Test
    void throwsNullIdentifierWhenSprintIdIsNull() {
        assertThrows(NullIdentifierException.class, () -> provider.getSprintAnalyticsData(null));
        verify(sprintRepository, never()).findById(any());
    }

    private IssueStatus status(Integer statusId) {
        return new IssueStatus(statusId, null);
    }
}
