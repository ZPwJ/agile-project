package io.github.student.agile.analytics;

import io.github.student.agile.analytics.domain.SprintEvent;
import io.github.student.agile.analytics.domain.SprintEventType;
import io.github.student.agile.analytics.repository.SprintEventRepository;
import io.github.student.agile.config.TestConfiguration;
import io.github.student.agile.resource.domain.Backlog;
import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.IssueStatus;
import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.domain.dictionary.IssueStatusID;
import io.github.student.agile.resource.dto.SprintDTO;
import io.github.student.agile.resource.dto.request.IssueMRO;
import io.github.student.agile.resource.repository.BacklogRepository;
import io.github.student.agile.resource.repository.IssueRepository;
import io.github.student.agile.resource.repository.IssueStatusRepository;
import io.github.student.agile.resource.repository.ProjectRepository;
import io.github.student.agile.resource.repository.SprintRepository;
import io.github.student.agile.resource.service.IssueService;
import io.github.student.agile.resource.service.SprintService;
import io.github.student.agile.resource.service.UserService;
import jakarta.transaction.Transactional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;

import java.time.Instant;
import java.time.ZonedDateTime;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static io.github.student.agile.builder.IssueBuilder.createIssueEntityWithIssueStatus;
import static io.github.student.agile.builder.ProjectBuilder.createProjectEntity;
import static io.github.student.agile.builder.SprintBuilder.createSprintEntity;
import static io.github.student.agile.builder.UserBuilder.createCurrentLoggedInUser;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(classes = TestConfiguration.class)
@Transactional
public class SprintEventRecordingTest {

    @Autowired
    private SprintService sprintService;

    @Autowired
    private IssueService issueService;

    @Autowired
    private SprintEventRepository sprintEventRepository;

    @Autowired
    private SprintRepository sprintRepository;

    @Autowired
    private IssueRepository issueRepository;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private BacklogRepository backlogRepository;

    @Autowired
    private IssueStatusRepository issueStatusRepository;

    @MockBean
    private UserService userService;

    private Project project;
    private Sprint sprint;
    private Issue issue;
    private Issue secondIssue;
    private IssueStatus toDoStatus;
    private IssueStatus inProgressStatus;
    private IssueStatus doneStatus;

    @BeforeEach
    void setUp() {
        Mockito.when(userService.getCurrentLoggedUser()).thenReturn(createCurrentLoggedInUser());

        toDoStatus = issueStatusRepository.findById(IssueStatusID.TO_DO.getStatusID()).orElseThrow();
        inProgressStatus = issueStatusRepository.findById(IssueStatusID.IN_PROGRESS.getStatusID()).orElseThrow();
        doneStatus = issueStatusRepository.findById(IssueStatusID.DONE.getStatusID()).orElseThrow();

        project = createProjectEntity();
        Backlog backlog = new Backlog();
        backlog.setIssues(new HashSet<>());
        backlogRepository.save(backlog);
        project.setBacklog(backlog);
        projectRepository.save(project);

        sprint = createSprintEntity(project, Boolean.FALSE);
        sprint.setActive(Boolean.FALSE);
        sprint.setIsDone(Boolean.FALSE);
        sprint.setSprintIssues(new HashSet<>());
        sprintRepository.save(sprint);

        issue = createIssueEntityWithIssueStatus(toDoStatus);
        issue.setProjectID(project.getId());
        issue.setEstimation(5);
        issueRepository.save(issue);

        secondIssue = createIssueEntityWithIssueStatus(toDoStatus);
        secondIssue.setProjectID(project.getId());
        secondIssue.setEstimation(3);
        issueRepository.save(secondIssue);

        backlog.getIssues().add(issue);
        backlog.getIssues().add(secondIssue);
        backlogRepository.save(backlog);
    }

    @Test
    void shouldRecordInitialAddedEventsOnStartSprint() {
        sprintService.addIssueToSprint(issue.getId(), sprint.getId());
        sprintService.startSprint(sprint.getId());

        Sprint startedSprint = sprintRepository.findById(sprint.getId()).orElseThrow();
        Instant expectedStartInstant = startedSprint.getStartDate().toInstant();

        List<SprintEvent> events = sprintEventRepository.findAllBySprintIdOrderByOccurredAtAscIdAsc(sprint.getId());

        assertFalse(events.isEmpty());
        assertTrue(events.stream().anyMatch(e ->
                e.getType() == SprintEventType.ADDED
                        && issue.getId().equals(e.getIssueId())
                        && expectedStartInstant.equals(e.getOccurredAt())
        ));
    }

    @Test
    void shouldNotRecordAddOrRemoveBeforeSprintStartsAndShouldRecordForActiveSprint() {
    
        sprintService.addIssueToSprint(issue.getId(), sprint.getId());
        sprintService.deleteIssueFromSprint(sprint.getId(), issue.getId());
        assertTrue(sprintEventRepository.findAllBySprintIdOrderByOccurredAtAscIdAsc(sprint.getId()).isEmpty());

       
        sprintService.addIssueToSprint(issue.getId(), sprint.getId());
        sprintService.startSprint(sprint.getId());

        sprintService.addIssueToSprint(secondIssue.getId(), sprint.getId());
        sprintService.deleteIssueFromSprint(sprint.getId(), secondIssue.getId());

        List<SprintEvent> events = sprintEventRepository.findAllBySprintIdOrderByOccurredAtAscIdAsc(sprint.getId());
        long addedCount = events.stream().filter(e -> e.getType() == SprintEventType.ADDED).count();
        long removedCount = events.stream().filter(e -> e.getType() == SprintEventType.REMOVED).count();

        assertEquals(2L, addedCount);
        assertEquals(1L, removedCount);
    }

   @Test
    void shouldRecordEstimationChangedAndCompletedEventsForActiveSprint() {
        sprintService.addIssueToSprint(issue.getId(), sprint.getId());
        sprintService.startSprint(sprint.getId());

        IssueMRO updateMRO = IssueMRO.builder()
                .issueID(issue.getId())
                .name(issue.getName())
                .description(issue.getDescription())
                .estimation(8)
                .projectID(project.getId())
                .issuePriorityID(issue.getIssuePriority() != null ? issue.getIssuePriority().getId() : null)
                .issueTypeID(issue.getIssueType() != null ? issue.getIssueType().getId() : null)
                .build();

        issueService.updateIssue(updateMRO);
        issueService.changeIssueStatus(issue.getId(), inProgressStatus.getId());

        List<IssueStatus> intermediateStatuses = issueStatusRepository.findAll().stream()
                .sorted(java.util.Comparator.comparing(IssueStatus::getId))
                .filter(s -> s.getId() > inProgressStatus.getId() && s.getId() <= doneStatus.getId())
                .toList();
        for (IssueStatus status : intermediateStatuses) {
            issueService.changeIssueStatus(issue.getId(), status.getId());
        }

        List<SprintEvent> events = sprintEventRepository.findAllBySprintIdOrderByOccurredAtAscIdAsc(sprint.getId());

        SprintEvent estimationEvent = events.stream()
                .filter(e -> e.getType() == SprintEventType.ESTIMATION_CHANGED)
                .findFirst()
                .orElse(null);
        assertNotNull(estimationEvent);
        assertEquals(8, estimationEvent.getEstimation());

        assertTrue(events.stream().anyMatch(e ->
                e.getType() == SprintEventType.STATUS_CHANGED && issue.getId().equals(e.getIssueId())
        ));
        assertTrue(events.stream().anyMatch(e ->
                e.getType() == SprintEventType.COMPLETED && issue.getId().equals(e.getIssueId())
        ));
    }
    @Test
    void shouldNotRecordEstimationChangedEventWhenEstimationIsUnchanged() {
        sprintService.addIssueToSprint(issue.getId(), sprint.getId());
        sprintService.startSprint(sprint.getId());

        IssueMRO updateMRO = IssueMRO.builder()
                .issueID(issue.getId())
                .name(issue.getName())
                .description(issue.getDescription())
                .estimation(issue.getEstimation())
                .projectID(project.getId())
                .issuePriorityID(issue.getIssuePriority() != null ? issue.getIssuePriority().getId() : null)
                .issueTypeID(issue.getIssueType() != null ? issue.getIssueType().getId() : null)
                .build();

        issueService.updateIssue(updateMRO);

        List<SprintEvent> estimationEvents = sprintEventRepository
                .findAllBySprintIdOrderByOccurredAtAscIdAsc(sprint.getId())
                .stream()
                .filter(e -> e.getType() == SprintEventType.ESTIMATION_CHANGED)
                .toList();

        assertTrue(estimationEvents.isEmpty());
    }

    @Test
    void shouldNotRecordEventsForIssueOutsideSprint() {
        IssueMRO updateMRO = IssueMRO.builder()
                .issueID(issue.getId())
                .name(issue.getName())
                .description(issue.getDescription())
                .estimation(13)
                .projectID(project.getId())
                .issuePriorityID(issue.getIssuePriority() != null ? issue.getIssuePriority().getId() : null)
                .issueTypeID(issue.getIssueType() != null ? issue.getIssueType().getId() : null)
                .build();

        issueService.updateIssue(updateMRO);

        List<SprintEvent> events = sprintEventRepository.findAllBySprintIdOrderByOccurredAtAscIdAsc(sprint.getId());
        assertTrue(events.isEmpty());
    }

    @Test
    void shouldSupportQueryingMultipleSprintIdsInOrder() {
        Sprint secondSprint = createSprintEntity(project, Boolean.FALSE);
        secondSprint.setName("Sprint 2");
        secondSprint.setActive(Boolean.FALSE);
        secondSprint.setIsDone(Boolean.FALSE);
        secondSprint.setSprintIssues(new HashSet<>());
        sprintRepository.save(secondSprint);

        sprintService.addIssueToSprint(issue.getId(), sprint.getId());
        sprintService.startSprint(sprint.getId());
        sprintService.stopSprint(project.getId());

        sprintService.addIssueToSprint(secondIssue.getId(), secondSprint.getId());
        sprintService.startSprint(secondSprint.getId());

        List<SprintEvent> allEvents = sprintEventRepository.findAllBySprintIdInOrderByOccurredAtAscIdAsc(
                Set.of(sprint.getId(), secondSprint.getId())
        );

        assertEquals(2, allEvents.size());
        assertEquals(sprint.getId(), allEvents.get(0).getSprintId());
        assertEquals(secondSprint.getId(), allEvents.get(1).getSprintId());
    }

    @Test
    void shouldRecordRemovedEventWhenIssueIsDeletedFromActiveSprint() {
        sprintService.addIssueToSprint(issue.getId(), sprint.getId());
        sprintService.startSprint(sprint.getId());

        issueService.deleteIssue(issue.getId());
        issueRepository.flush();

        List<SprintEvent> removed = sprintEventRepository.findAllBySprintIdOrderByOccurredAtAscIdAsc(sprint.getId())
                .stream()
                .filter(e -> e.getType() == SprintEventType.REMOVED)
                .toList();
        assertEquals(1, removed.size());
        assertEquals(issue.getId(), removed.get(0).getIssueId());
        assertEquals(5, removed.get(0).getEstimation());
        assertFalse(issueRepository.existsById(issue.getId()));
    }

    @Test
    void shouldNotRecordEventsWhenIssueIsDeletedFromPlannedSprint() {
        sprintService.addIssueToSprint(issue.getId(), sprint.getId());

        issueService.deleteIssue(issue.getId());
        issueRepository.flush();

        assertTrue(sprintEventRepository.findAllBySprintIdOrderByOccurredAtAscIdAsc(sprint.getId()).isEmpty());
    }

    @Test
    void shouldKeepActualStartDateWhenActiveSprintIsUpdated() {
        sprintService.addIssueToSprint(issue.getId(), sprint.getId());
        sprintService.startSprint(sprint.getId());
        ZonedDateTime actualStart = sprintRepository.findById(sprint.getId()).orElseThrow().getStartDate();

        for (ZonedDateTime requestedStart : Arrays.asList(actualStart.minusDays(3), null)) {
            SprintDTO result = sprintService.updateSprint(SprintDTO.builder()
                    .id(sprint.getId())
                    .name("Renamed sprint")
                    .sprintGoal("New goal")
                    .startTime(requestedStart)
                    .projectID(project.getId())
                    .build());

            assertEquals(actualStart, result.getStartTime());
        }

        Sprint updated = sprintRepository.findById(sprint.getId()).orElseThrow();
        assertEquals("Renamed sprint", updated.getName());
        assertEquals("New goal", updated.getSprintGoal());
        assertEquals(actualStart, updated.getStartDate());
        assertTrue(sprintEventRepository.findAllBySprintIdOrderByOccurredAtAscIdAsc(sprint.getId()).stream()
                .anyMatch(e -> e.getType() == SprintEventType.ADDED
                        && e.getOccurredAt().equals(updated.getStartDate().toInstant())));
    }

    @Test
    void shouldAllowChangingStartDateOfPlannedSprint() {
        ZonedDateTime plannedStart = ZonedDateTime.parse("2026-03-02T09:00:00Z");

        sprintService.updateSprint(SprintDTO.builder()
                .id(sprint.getId())
                .name(sprint.getName())
                .startTime(plannedStart)
                .projectID(project.getId())
                .build());

        assertEquals(plannedStart, sprintRepository.findById(sprint.getId()).orElseThrow().getStartDate());
    }
}
