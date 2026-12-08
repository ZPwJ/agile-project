package io.github.student.agile.service;

import io.github.student.agile.exception.definition.NullIdentifierException;
import io.github.student.agile.exception.definition.SprintNotFoundException;
import io.github.student.agile.exception.definition.SprintSnapshotNotFoundException;
import io.github.student.agile.resource.domain.*;
import io.github.student.agile.resource.dto.SprintSummaryDTO;
import io.github.student.agile.resource.mapper.SprintSummaryDTOMapper;
import io.github.student.agile.resource.repository.IssueRepository;
import io.github.student.agile.resource.repository.SprintIssueSnapshotRepository;
import io.github.student.agile.resource.repository.SprintRepository;
import io.github.student.agile.resource.repository.SprintScopeEventRepository;
import io.github.student.agile.resource.service.SprintSummaryServiceImpl;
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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SprintSummaryServiceTest {

    @Mock
    private SprintRepository sprintRepository;

    @Mock
    private IssueRepository issueRepository;

    @Mock
    private SprintIssueSnapshotRepository sprintIssueSnapshotRepository;

    @Mock
    private SprintScopeEventRepository sprintScopeEventRepository;

    private SprintSummaryServiceImpl sprintSummaryService;

    private Sprint sprint;

    @BeforeEach
    void setUp() {
        SprintSummaryDTOMapper sprintSummaryDTOMapper = new SprintSummaryDTOMapper();
        sprintSummaryService = new SprintSummaryServiceImpl(
                sprintRepository,
                issueRepository,
                new SprintFinalSnapshotReader(sprintIssueSnapshotRepository),
                sprintScopeEventRepository,
                sprintSummaryDTOMapper
        );

        Project project = Project.builder()
                .id(10)
                .name("Test Project")
                .build();

        sprint = Sprint.builder()
                .id(20)
                .name("Sprint 1")
                .startDate(ZonedDateTime.parse("2026-12-01T09:00:00Z"))
                .endDate(ZonedDateTime.parse("2026-12-05T18:00:00Z"))
                .project(project)
                .build();
    }

    @Test
    void returnsZeroSummaryForEmptySprint() {
        when(sprintRepository.findById(20)).thenReturn(Optional.of(sprint));
        when(issueRepository.findAllBySprint(sprint)).thenReturn(List.of());

        SprintSummaryDTO result = sprintSummaryService.getSprintSummary(20);

        assertEquals(20, result.getSprintId());
        assertEquals("Sprint 1", result.getSprintName());
        assertEquals(10, result.getProjectId());
        assertEquals(0, result.getTotalIssues());
        assertEquals(0, result.getCompletedIssues());
        assertEquals(0, result.getUncompletedIssues());
        assertEquals(0, result.getVelocity());
        assertEquals(0, result.getUncompletedEstimateSum());
    }

    @Test
    void doesNotAddUncompletedIssuesToVelocity() {
        Issue issue = Issue.builder()
                .estimation(8)
                .issueStatus(status(IN_PROGRESS.getStatusID()))
                .build();

        when(sprintRepository.findById(20)).thenReturn(Optional.of(sprint));
        when(issueRepository.findAllBySprint(sprint)).thenReturn(List.of(issue));

        SprintSummaryDTO result = sprintSummaryService.getSprintSummary(20);

        assertEquals(1, result.getTotalIssues());
        assertEquals(0, result.getCompletedIssues());
        assertEquals(1, result.getUncompletedIssues());
        assertEquals(0, result.getVelocity());
        assertEquals(8, result.getUncompletedEstimateSum());
    }

    @Test
    void missingEstimationIsCountedAsZeroPoints() {
        Issue completedWithoutEstimation = Issue.builder()
                .estimation(null)
                .issueStatus(status(DONE.getStatusID()))
                .build();

        Issue uncompletedWithoutEstimation = Issue.builder()
                .estimation(null)
                .issueStatus(status(IN_PROGRESS.getStatusID()))
                .build();

        when(sprintRepository.findById(20)).thenReturn(Optional.of(sprint));
        when(issueRepository.findAllBySprint(sprint)).thenReturn(List.of(
                completedWithoutEstimation,
                uncompletedWithoutEstimation
        ));

        SprintSummaryDTO result = sprintSummaryService.getSprintSummary(20);

        assertEquals(2, result.getTotalIssues());
        assertEquals(1, result.getCompletedIssues());
        assertEquals(1, result.getUncompletedIssues());
        assertEquals(0, result.getVelocity());
        assertEquals(0, result.getUncompletedEstimateSum());
    }

    @Test
    void countsOnlyDoneIssuesWhenCalculatingVelocity() {
        Issue completed = Issue.builder()
                .estimation(5)
                .issueStatus(status(DONE.getStatusID()))
                .build();
        Issue uncompleted = Issue.builder()
                .estimation(13)
                .issueStatus(status(IN_PROGRESS.getStatusID()))
                .build();

        when(sprintRepository.findById(20)).thenReturn(Optional.of(sprint));
        when(issueRepository.findAllBySprint(sprint)).thenReturn(List.of(completed, uncompleted));

        SprintSummaryDTO result = sprintSummaryService.getSprintSummary(20);

        assertEquals(2, result.getTotalIssues());
        assertEquals(1, result.getCompletedIssues());
        assertEquals(1, result.getUncompletedIssues());
        assertEquals(5, result.getVelocity());
        assertEquals(13, result.getUncompletedEstimateSum());
    }

    @Test
    void throwsNotFoundExceptionForUnknownSprint() {
        when(sprintRepository.findById(999)).thenReturn(Optional.empty());

        assertThrows(SprintNotFoundException.class,
                () -> sprintSummaryService.getSprintSummary(999));
    }

    @Test
    void throwsNullIdentifierExceptionForNullSprintId() {
        assertThrows(NullIdentifierException.class,
                () -> sprintSummaryService.getSprintSummary(null));
    }

    @Test
    void usesSprintSnapshotForCompletedSprint() {
        sprint.setIsDone(true);
        SprintIssueSnapshot completed = SprintIssueSnapshot.builder()
                .sprintId(sprint.getId())
                .issueId(1)
                .estimation(5)
                .completed(true)
                .build();
        SprintIssueSnapshot uncompleted = SprintIssueSnapshot.builder()
                .sprintId(sprint.getId())
                .issueId(2)
                .estimation(3)
                .completed(false)
                .build();

        when(sprintRepository.findById(20)).thenReturn(Optional.of(sprint));
        when(sprintIssueSnapshotRepository.findAllBySprintIdOrderByIssueIdAsc(20))
                .thenReturn(List.of(completed, uncompleted));

        SprintSummaryDTO result = sprintSummaryService.getSprintSummary(20);

        assertEquals(2, result.getTotalIssues());
        assertEquals(1, result.getCompletedIssues());
        assertEquals(1, result.getUncompletedIssues());
        assertEquals(5, result.getVelocity());
        assertEquals(3, result.getUncompletedEstimateSum());
    }

    @Test
    void throwsSnapshotNotFoundForCompletedSprintWithoutSnapshot() {
        sprint.setIsDone(true);

        when(sprintRepository.findById(20)).thenReturn(Optional.of(sprint));
        when(sprintIssueSnapshotRepository.findAllBySprintIdOrderByIssueIdAsc(20))
                .thenReturn(List.of());

        assertThrows(SprintSnapshotNotFoundException.class,
                () -> sprintSummaryService.getSprintSummary(20));
    }

    private IssueStatus status(Integer statusId) {
        return new IssueStatus(statusId, null);
    }
}
