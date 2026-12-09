package io.github.student.agile.service;

import io.github.student.agile.exception.definition.IssueSprintMismatchException;
import io.github.student.agile.builder.SprintBuilder;
import io.github.student.agile.config.TestConfiguration;
import io.github.student.agile.resource.domain.Backlog;
import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.IssueStatus;
import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.domain.SprintScopeEvent;
import io.github.student.agile.resource.domain.dictionary.SprintScopeEventType;
import io.github.student.agile.resource.dto.SprintDTO;
import io.github.student.agile.resource.repository.BacklogRepository;
import io.github.student.agile.resource.repository.IssueRepository;
import io.github.student.agile.resource.repository.IssueStatusRepository;
import io.github.student.agile.resource.repository.ProjectRepository;
import io.github.student.agile.resource.repository.SprintIssueSnapshotRepository;
import io.github.student.agile.resource.repository.SprintRepository;
import io.github.student.agile.resource.repository.SprintScopeEventRepository;
import io.github.student.agile.resource.service.SprintService;
import io.github.student.agile.resource.service.UserService;
import jakarta.transaction.Transactional;
import org.apache.commons.lang3.RandomStringUtils;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.mockito.internal.util.collections.Sets;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static io.github.student.agile.builder.IssueBuilder.createIssueEntity;
import static io.github.student.agile.builder.IssueBuilder.createIssueEntityWithIssueStatus;
import static io.github.student.agile.builder.IssueBuilder.createIssueEntityWithSprint;
import static io.github.student.agile.builder.ProjectBuilder.createProjectEntity;
import static io.github.student.agile.builder.SprintBuilder.SPRINT_NAME;
import static io.github.student.agile.builder.SprintBuilder.createSprint;
import static io.github.student.agile.builder.SprintBuilder.createSprintEntity;
import static io.github.student.agile.builder.UserBuilder.createCurrentLoggedInUser;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.ACTIVE_SPRINT_EXISTS;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.EMPTY_SPRINT;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.ISSUE_ALREADY_HAS_SPRINT;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.ISSUE_DOES_NOT_EXISTS;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.NO_ACTIVE_SPRINT_IN_PROJECT;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.PROJECT_DOES_NOT_EXISTS;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.SPRINT_DOES_NOT_EXISTS;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.SPRINT_NAME_NOT_UNIQUE;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.SPRINT_START_DATE_IN_THE_FUTURE;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.DONE;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.IN_PROGRESS;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.TO_DO;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(classes = TestConfiguration.class)
@Import(SprintServiceTest.FixedClockConfiguration.class)
@Transactional
public class SprintServiceTest {

    @Autowired
    private SprintService sprintService;

    @Autowired
    private BacklogRepository backlogRepository;

    @Autowired
    private SprintRepository sprintRepository;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private IssueRepository issueRepository;

    @Autowired
    private IssueStatusRepository issueStatusRepository;

    @Autowired
    private SprintIssueSnapshotRepository sprintIssueSnapshotRepository;

    @Autowired
    private SprintScopeEventRepository sprintScopeEventRepository;

    @MockBean
    private UserService userService;

    private static final Instant FIXED_NOW = Instant.parse("2026-11-20T10:15:30Z");

    @org.springframework.boot.test.context.TestConfiguration
    static class FixedClockConfiguration {

        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(FIXED_NOW, ZoneOffset.UTC);
        }
    }

    private Project defaultScrumProject;

    @BeforeEach
    void setUp() {

        Mockito.when(userService.getCurrentLoggedUser()).thenReturn(createCurrentLoggedInUser());

        Project project = createProjectEntity();
        projectRepository.save(project);
        defaultScrumProject = project;
    }

    @Test
    public void getActiveSprint_happyPathTest() {

        //given
        sprintRepository.save(createSprintEntity(defaultScrumProject, Boolean.TRUE));

        //when
        SprintDTO activeSprint = sprintService.getActiveSprint(defaultScrumProject.getId());

        //then
        assertEquals(Boolean.TRUE, activeSprint.getActive());
        assertEquals(SPRINT_NAME, activeSprint.getName());
        assertEquals(defaultScrumProject.getId(), activeSprint.getProjectID());
    }

    @Test
    public void getActiveSprint_returnsNullWhenThereIsNoActiveSprint() {

        //given + when
        SprintDTO activeSprint = sprintService.getActiveSprint(defaultScrumProject.getId());

        //then
        Assertions.assertNull(activeSprint);
    }

    @Test
    public void getActiveSprint_throwsProjectDoesNotExistsExceptionText() {

        //given
        Integer fakeProjectID = defaultScrumProject.getId() + 1;

        //when
        Exception exception = assertThrows(RuntimeException.class, () -> sprintService.getActiveSprint(fakeProjectID));

        //then
        assertEquals(PROJECT_DOES_NOT_EXISTS, exception.getMessage());
    }

    @Test
    public void getAllNonActivatedSprints_happyPathTest() {

        //given
        int sprintsAmount = 3;
        List<SprintDTO> sprintDTOList = new ArrayList<>(Collections.nCopies(3, SprintBuilder.createSprint(defaultScrumProject.getId())));
        long expectedSprintsAmount = sprintRepository.count() + sprintsAmount;

        //when
        List<SprintDTO> createdSprints = new ArrayList<>();
        sprintDTOList.forEach(sprint -> {
            sprint.setName(RandomStringUtils.random(15));
            createdSprints.add(sprintService.createSprint(sprint));
        });
        long actualSprintsAmount = sprintRepository.count();

        //then
        assertEquals(expectedSprintsAmount, actualSprintsAmount);
        createdSprints.forEach(created -> assertEquals(Boolean.FALSE, created.getActive()));
    }

    @Test
    public void createSprint_happyPathTest() {

        //given
        SprintDTO sprintDTO = createSprint(defaultScrumProject.getId());
        long expectedSprintsAmount = sprintRepository.count() + 1;

        //when
        SprintDTO createdSprint = sprintService.createSprint(sprintDTO);
        long actualSprintsAmount = sprintRepository.count();

        //then
        assertEquals(expectedSprintsAmount, actualSprintsAmount);
        assertEquals(sprintDTO.getName(), createdSprint.getName());
        assertEquals(sprintDTO.getStartTime(), createdSprint.getStartTime());
        assertEquals(sprintDTO.getProjectID(), createdSprint.getProjectID());
        assertEquals(Boolean.FALSE, createdSprint.getActive());
        assertEquals(sprintDTO.getSprintGoal(), createdSprint.getSprintGoal());
    }

    @Test
    public void createSprint_throwsSprintNameIsNotUniqueExceptionTest() {

        //given
        sprintRepository.save(createSprintEntity(defaultScrumProject, Boolean.FALSE));

        //when
        Exception exception = assertThrows(RuntimeException.class, () -> sprintService.createSprint(createSprint(defaultScrumProject.getId())));

        //then
        assertEquals(SPRINT_NAME_NOT_UNIQUE, exception.getMessage());
    }

    @Test
    public void createSprint_throwsProjectDoesNotExistsExceptionTest() {

        //given
        Integer fakeProjectID = defaultScrumProject.getId() + 1;
        SprintDTO sprintDTO = createSprint(fakeProjectID);

        //when
        Exception exception = Assertions.assertThrows(RuntimeException.class, () -> sprintService.createSprint(sprintDTO));

        //then
        assertEquals(PROJECT_DOES_NOT_EXISTS, exception.getMessage());
    }

    @Test
    void updateSprintRejectsUnknownProject() {
        SprintDTO update = createSprint(Integer.MAX_VALUE);

        RuntimeException exception = assertThrows(RuntimeException.class, () -> sprintService.updateSprint(update));

        assertEquals(PROJECT_DOES_NOT_EXISTS, exception.getMessage());
    }

    @Test
    void updateSprintRejectsUnknownSprint() {
        SprintDTO update = createSprint(defaultScrumProject.getId());
        update.setId(Integer.MAX_VALUE);

        RuntimeException exception = assertThrows(RuntimeException.class, () -> sprintService.updateSprint(update));

        assertEquals(SPRINT_DOES_NOT_EXISTS, exception.getMessage());
    }

    @Test
    void updateSprintRejectsDuplicateNameAndPreservesExistingSprint() {
        SprintDTO first = createSprint(defaultScrumProject.getId());
        first.setName("First sprint");
        SprintDTO existing = sprintService.createSprint(first);
        SprintDTO second = createSprint(defaultScrumProject.getId());
        second.setName("Second sprint");
        sprintService.createSprint(second);

        existing.setName(second.getName());
        RuntimeException exception = assertThrows(RuntimeException.class, () -> sprintService.updateSprint(existing));

        assertEquals(SPRINT_NAME_NOT_UNIQUE, exception.getMessage());
        assertEquals("First sprint", sprintRepository.findById(existing.getId()).orElseThrow().getName());
    }

    @Test
    void getAllNonActivatedSprintsRejectsUnknownProject() {
        RuntimeException exception = assertThrows(RuntimeException.class,
                () -> sprintService.getAllNonActivatedSprints(Integer.MAX_VALUE));

        assertEquals(PROJECT_DOES_NOT_EXISTS, exception.getMessage());
    }

    @Test
    public void addIssueToSprint_happyPathTest() {

        //given
        Integer sprintID = sprintRepository.save(createSprintEntity(defaultScrumProject, Boolean.FALSE)).getId();
        Issue issue = createIssueEntity();
        issue.setProjectID(defaultScrumProject.getId());
        Integer issueID = issueRepository.save(issue).getId();

        //when
        sprintService.addIssueToSprint(issueID, sprintID);
        Issue issueAfterSave = issueRepository.findById(issueID).isPresent() ? issueRepository.findById(issueID).get() : null;

        //then
        assertNotNull(issueAfterSave);
        assertEquals(sprintID, issueAfterSave.getSprint().getId());
    }

    @Test
    public void addIssueToSprint_throwsIssueDoesNotExistsExceptionTest() {

        //given
        Integer fakeIssueID = -10;

        //when
        Exception exception = assertThrows(RuntimeException.class, () -> sprintService.addIssueToSprint(fakeIssueID, null));

        //then
        assertEquals(ISSUE_DOES_NOT_EXISTS, exception.getMessage());
    }

    @Test
    public void addIssueToSprint_throwsSprintDoesNotExistsExceptionTest() {

        //given
        Integer issueID = issueRepository.save(createIssueEntity()).getId();
        Integer fakeSprintID = -10;

        //when
        Exception exception = assertThrows(RuntimeException.class, () -> sprintService.addIssueToSprint(issueID, fakeSprintID));

        //then
        assertEquals(SPRINT_DOES_NOT_EXISTS, exception.getMessage());
    }

    @Test
    public void addIssueToSprint_throwsIssueAlreadyHasSprintExceptionTest() {

        //given
        Sprint sprint = sprintRepository.save(createSprintEntity(defaultScrumProject, Boolean.FALSE));
        Issue issue = issueRepository.save(createIssueEntityWithSprint(sprint));

        //when
        Exception exception = assertThrows(RuntimeException.class, () -> sprintService.addIssueToSprint(issue.getId(), sprint.getId()));

        //then
        assertEquals(ISSUE_ALREADY_HAS_SPRINT, exception.getMessage());
    }

    @Test
    public void startSprint_happyPathTest() {

        //given
        Sprint sprint = sprintRepository.save(createSprintEntity(defaultScrumProject, Boolean.FALSE));
        Issue issue = issueRepository.save(createIssueEntityWithSprint(sprint));
        sprint.setSprintIssues(new HashSet<>(List.of(issue)));
        sprintRepository.save(sprint);

        //when
        sprintService.startSprint(sprint.getId());
        boolean existsActiveSprint = sprintRepository.findByActiveAndProject(Boolean.TRUE, defaultScrumProject).isPresent() ? sprintRepository.findByActiveAndProject(Boolean.TRUE, defaultScrumProject).get().getActive() : false;

        //then
        assertTrue(existsActiveSprint);
    }

    @Test
    public void startSprint_throwsActiveSprintAlreadyExistsExceptionTest() {

        //given
        sprintRepository.save(createSprintEntity(defaultScrumProject, Boolean.TRUE));
        Integer unactivatedSprintID = sprintRepository.save(createSprintEntity(defaultScrumProject, Boolean.FALSE)).getId();

        //when
        Exception exception = assertThrows(RuntimeException.class, () -> sprintService.startSprint(unactivatedSprintID));

        //then
        assertEquals(ACTIVE_SPRINT_EXISTS, exception.getMessage());
    }

    @Test
    public void startSprint_throwsSprintDoesNotExistsExceptionTest() {

        //given
        Integer fakeSprintID = -10;

        //when
        Exception exception = assertThrows(RuntimeException.class, () -> sprintService.startSprint(fakeSprintID));

        //then
        assertEquals(SPRINT_DOES_NOT_EXISTS, exception.getMessage());
    }

    @Test
    public void startSprint_throwsEmptySprintExceptionTest() {

        //given
        Integer sprintWithoutIssuesID = sprintRepository.save(createSprintEntity(defaultScrumProject, Boolean.FALSE)).getId();

        //when
        Exception exception = assertThrows(RuntimeException.class, () -> sprintService.startSprint(sprintWithoutIssuesID));

        //then
        assertEquals(EMPTY_SPRINT, exception.getMessage());
    }

    @Test
    public void startSprint_throwsSprintStartDateInTheFutureExceptionTest() {

        //given
        ZonedDateTime futureDate = ZonedDateTime.now().plusDays(1);

        Sprint sprint = sprintRepository.save(createSprintEntity(defaultScrumProject, Boolean.FALSE));
        Issue issue = issueRepository.save(createIssueEntityWithSprint(sprint));
        sprint.setSprintIssues(new HashSet<>(List.of(issue)));
        sprint.setStartDate(futureDate);
        sprintRepository.save(sprint);

        //when
        Exception exception = assertThrows(RuntimeException.class, () -> sprintService.startSprint(sprint.getId()));

        //then
        assertEquals(SPRINT_START_DATE_IN_THE_FUTURE, exception.getMessage());
    }

    @Test
    public void stopSprint_happyPathTest() {

        //given
        SprintWithIssues preparedSprintToStop = prepareSprintWithIssuesToStop();
        Sprint activeSprint = preparedSprintToStop.sprint();
        Issue inProgressIssue = preparedSprintToStop.otherIssue();
        Issue doneIssue = preparedSprintToStop.doneIssue();
        ZonedDateTime doneIssueCompletedAt = ZonedDateTime.parse("2026-11-20T10:15:30Z");
        doneIssue.setCompletedAt(doneIssueCompletedAt);
        issueRepository.save(doneIssue);

        //when
        sprintService.stopSprint(defaultScrumProject.getId());
        Sprint sprintAfterStopOperation = sprintRepository.findById(activeSprint.getId()).orElse(null);

        //then
        assertEquals(TO_DO.getStatusID(), inProgressIssue.getIssueStatus().getId());
        assertEquals(DONE.getStatusID(), doneIssue.getIssueStatus().getId());
        assertNull(inProgressIssue.getSprint());
        assertNull(doneIssue.getSprint());
        assertNotNull(sprintAfterStopOperation);
        assertFalse(sprintAfterStopOperation.getActive());
        assertTrue(sprintAfterStopOperation.getIsDone());
        assertNotNull(sprintAfterStopOperation.getEndDate());

        var snapshots = sprintIssueSnapshotRepository
                .findAllBySprintIdOrderByIssueIdAsc(activeSprint.getId());
        assertEquals(2, snapshots.size());
        assertTrue(snapshots.stream().anyMatch(snapshot -> snapshot.getIssueId().equals(doneIssue.getId()) && snapshot.getCompleted()));
        assertTrue(snapshots.stream().anyMatch(snapshot -> snapshot.getIssueId().equals(inProgressIssue.getId()) && !snapshot.getCompleted()));
        assertTrue(snapshots.stream().anyMatch(snapshot -> snapshot.getIssueId().equals(doneIssue.getId())
                && doneIssueCompletedAt.equals(snapshot.getCompletedAt())));
        assertTrue(snapshots.stream().anyMatch(snapshot -> snapshot.getIssueId().equals(inProgressIssue.getId())
                && snapshot.getCompletedAt() == null));
    }

    @Test
    public void stopSprint_throwsProjectDoesNotExistsExceptionTest() {

        //given
        Integer fakeProjectID = -10;

        //when
        Exception exception = assertThrows(RuntimeException.class, () -> sprintService.stopSprint(fakeProjectID));

        //then
        assertEquals(PROJECT_DOES_NOT_EXISTS, exception.getMessage());
    }

    @Test
    public void stopSprint_throwsThereIsNoActiveSprintExceptionTest() {

        //given
        sprintRepository.save(createSprintEntity(defaultScrumProject, Boolean.FALSE));

        //when
        Exception exception = assertThrows(RuntimeException.class, () -> sprintService.stopSprint(defaultScrumProject.getId()));

        //then
        assertEquals(NO_ACTIVE_SPRINT_IN_PROJECT, exception.getMessage());
    }

    @Test
    public void deleteSprint_emptySprint_happyPathTest() {

        //given
        Integer sprintToDeleteID = sprintRepository.save(createSprintEntity(defaultScrumProject, Boolean.FALSE)).getId();
        long expectedSprintsAmount = sprintRepository.count() - 1;

        //when
        sprintService.deleteSprint(sprintToDeleteID);
        long actualSprintsAmount = sprintRepository.count();

        //then
        assertEquals(expectedSprintsAmount, actualSprintsAmount);
    }

    @Test
    public void deleteSprint_withIssues_happyPathTest() {

        //given
        Sprint sprint = sprintRepository.save(createSprintEntity(defaultScrumProject, Boolean.FALSE));
        Issue issue = issueRepository.save(createIssueEntityWithSprint(sprint));
        sprint.setSprintIssues(new HashSet<>(Sets.newSet(issue)));
        sprintRepository.save(sprint);
        long expectedSprintsAmount = sprintRepository.count() - 1;

        //when
        sprintService.deleteSprint(sprint.getId());
        long actualSprintsAmount = sprintRepository.count();

        //then
        assertEquals(expectedSprintsAmount, actualSprintsAmount);
        assertNull(issue.getSprint());
    }

    @Test
    public void deleteSprint_throwsSprintDoesNotExistsExceptionTest() {

        //given
        Integer fakeSprintID = -10;

        //when
        Exception exception = assertThrows(RuntimeException.class, () -> sprintService.deleteSprint(fakeSprintID));

        //then
        assertEquals(SPRINT_DOES_NOT_EXISTS, exception.getMessage());
    }

    @Test
    public void deleteIssueFromSprint_happyPathTest() {

        //given
        Sprint sprint = sprintRepository.save(createSprintEntity(defaultScrumProject, Boolean.FALSE));
        Issue issue = issueRepository.save(createIssueEntityWithSprint(sprint));
        sprint.setSprintIssues(new HashSet<>(Sets.newSet(issue)));
        sprintRepository.save(sprint);

        //when
        sprintService.deleteIssueFromSprint(sprint.getId(), issue.getId());

        //then
        assertNull(issue.getSprint());
        assertFalse(sprint.getSprintIssues().contains(issue));
    }

    @Test
    public void deleteIssueFromSprint_throwsSprintDoesNotExistsExceptionTest() {

        //given
        Sprint sprint = sprintRepository.save(createSprintEntity(defaultScrumProject, Boolean.FALSE));
        issueRepository.save(createIssueEntityWithSprint(sprint));
        Integer fakeSprintID = sprint.getId() + 1;

        //when
        Exception exception = assertThrows(RuntimeException.class, () -> sprintService.deleteIssueFromSprint(fakeSprintID, null));

        //then
        assertEquals(SPRINT_DOES_NOT_EXISTS, exception.getMessage());
    }

    @Test
    public void deleteIssueFromSprint_throwsIssueDoesNotExistsExceptionTest() {

        //given
        Sprint sprint = sprintRepository.save(createSprintEntity(defaultScrumProject, Boolean.FALSE));
        Issue issue = issueRepository.save(createIssueEntityWithSprint(sprint));
        Integer fakeIssueID = issue.getId() + 1;

        //when
        Exception exception = assertThrows(RuntimeException.class, () -> sprintService.deleteIssueFromSprint(sprint.getId(), fakeIssueID));

        //then
        assertEquals(ISSUE_DOES_NOT_EXISTS, exception.getMessage());
    }

    @Test
    public void startSprint_recordsStartScopeEventForEachIssueTest() {

        //given
        Sprint sprint = sprintRepository.save(createSprintEntity(defaultScrumProject, Boolean.FALSE));
        Issue estimatedIssue = createIssueEntityWithSprint(sprint);
        estimatedIssue.setEstimation(5);
        Issue notEstimatedIssue = createIssueEntityWithSprint(sprint);
        notEstimatedIssue.setEstimation(null);
        issueRepository.save(estimatedIssue);
        issueRepository.save(notEstimatedIssue);
        sprint.setSprintIssues(new HashSet<>(List.of(estimatedIssue, notEstimatedIssue)));
        sprintRepository.save(sprint);

        //when
        sprintService.startSprint(sprint.getId());
        List<SprintScopeEvent> events = sprintScopeEventRepository.findAllBySprintIdOrderByOccurredAtAscIdAsc(sprint.getId());

        //then
        assertEquals(2, events.size());
        assertTrue(events.stream().allMatch(event -> event.getType() == SprintScopeEventType.START));
        assertTrue(events.stream().allMatch(event -> event.getOccurredAt().toInstant().equals(FIXED_NOW)));
        assertTrue(events.stream().anyMatch(event -> event.getIssueId().equals(estimatedIssue.getId()) && event.getEstimation() == 5));
        assertTrue(events.stream().anyMatch(event -> event.getIssueId().equals(notEstimatedIssue.getId()) && event.getEstimation() == 0));
    }

    @Test
    public void addIssueToSprint_recordsAddedScopeEventWhenSprintIsActiveTest() {

        //given
        Integer sprintID = sprintRepository.save(createSprintEntity(defaultScrumProject, Boolean.TRUE)).getId();
        Issue issue = createIssueEntity();
        issue.setEstimation(8);
        issue.setProjectID(defaultScrumProject.getId());
        Integer issueID = issueRepository.save(issue).getId();

        //when
        sprintService.addIssueToSprint(issueID, sprintID);
        List<SprintScopeEvent> events = sprintScopeEventRepository.findAllBySprintIdOrderByOccurredAtAscIdAsc(sprintID);

        //then
        assertEquals(1, events.size());
        SprintScopeEvent event = events.get(0);
        assertEquals(SprintScopeEventType.ADDED, event.getType());
        assertEquals(issueID, event.getIssueId());
        assertEquals(8, event.getEstimation());
        assertEquals(FIXED_NOW, event.getOccurredAt().toInstant());
    }

    @Test
    public void addIssueToSprint_doesNotRecordScopeEventWhenSprintIsNotActiveTest() {

        //given
        Integer sprintID = sprintRepository.save(createSprintEntity(defaultScrumProject, Boolean.FALSE)).getId();
        Issue issue = createIssueEntity();
        issue.setProjectID(defaultScrumProject.getId());
        Integer issueID = issueRepository.save(issue).getId();

        //when
        sprintService.addIssueToSprint(issueID, sprintID);

        //then
        assertTrue(sprintScopeEventRepository.findAllBySprintIdOrderByOccurredAtAscIdAsc(sprintID).isEmpty());
    }

    @Test
    public void deleteIssueFromSprint_recordsRemovedScopeEventWhenSprintIsActiveTest() {

        //given
        Sprint sprint = sprintRepository.save(createSprintEntity(defaultScrumProject, Boolean.TRUE));
        Issue issue = createIssueEntityWithSprint(sprint);
        issue.setEstimation(3);
        issueRepository.save(issue);
        sprint.setSprintIssues(new HashSet<>(Sets.newSet(issue)));
        sprintRepository.save(sprint);

        //when
        sprintService.deleteIssueFromSprint(sprint.getId(), issue.getId());
        List<SprintScopeEvent> events = sprintScopeEventRepository.findAllBySprintIdOrderByOccurredAtAscIdAsc(sprint.getId());

        //then
        assertEquals(1, events.size());
        SprintScopeEvent event = events.get(0);
        assertEquals(SprintScopeEventType.REMOVED, event.getType());
        assertEquals(issue.getId(), event.getIssueId());
        assertEquals(3, event.getEstimation());
        assertEquals(FIXED_NOW, event.getOccurredAt().toInstant());
    }

    @Test
    public void deleteIssueFromSprint_recordsCompletionTimeOfRemovedIssueTest() {

        //given
        Sprint sprint = sprintRepository.save(createSprintEntity(defaultScrumProject, Boolean.TRUE));
        Issue issue = createIssueEntityWithSprint(sprint);
        ZonedDateTime completedAt = ZonedDateTime.parse("2026-11-19T08:00:00Z");
        issue.setCompletedAt(completedAt);
        issueRepository.save(issue);
        sprint.setSprintIssues(new HashSet<>(Sets.newSet(issue)));
        sprintRepository.save(sprint);

        //when
        sprintService.deleteIssueFromSprint(sprint.getId(), issue.getId());
        List<SprintScopeEvent> events = sprintScopeEventRepository.findAllBySprintIdOrderByOccurredAtAscIdAsc(sprint.getId());

        //then
        assertEquals(1, events.size());
        assertEquals(completedAt.toInstant(), events.get(0).getCompletedAt().toInstant());
    }

    @Test
    public void deleteIssueFromSprint_doesNotRecordScopeEventWhenSprintIsNotActiveTest() {

        //given
        Sprint sprint = sprintRepository.save(createSprintEntity(defaultScrumProject, Boolean.FALSE));
        Issue issue = issueRepository.save(createIssueEntityWithSprint(sprint));
        sprint.setSprintIssues(new HashSet<>(Sets.newSet(issue)));
        sprintRepository.save(sprint);

        //when
        sprintService.deleteIssueFromSprint(sprint.getId(), issue.getId());

        //then
        assertTrue(sprintScopeEventRepository.findAllBySprintIdOrderByOccurredAtAscIdAsc(sprint.getId()).isEmpty());
    }

    @Test
    public void deleteIssueFromSprint_rejectsUnassignedIssueTest() {

        //given
        Sprint sprint = createSprintEntity(defaultScrumProject, Boolean.TRUE);
        sprint.setSprintIssues(new HashSet<>());
        Integer sprintID = sprintRepository.save(sprint).getId();
        Integer issueID = issueRepository.save(createIssueEntity()).getId();

        //when
        assertThrows(IssueSprintMismatchException.class, () -> sprintService.deleteIssueFromSprint(sprintID, issueID));

        //then
        assertTrue(sprintScopeEventRepository.findAllBySprintIdOrderByOccurredAtAscIdAsc(sprintID).isEmpty());
    }

    private SprintWithIssues prepareSprintWithIssuesToStop() {

        // get issue proper statuses
        IssueStatus inProgressStatus = issueStatusRepository.getReferenceById(IN_PROGRESS.getStatusID());
        IssueStatus doneStatus = issueStatusRepository.getReferenceById(DONE.getStatusID());

        // create issues with statuses
        Issue inProgressIssue = createIssueEntityWithIssueStatus(inProgressStatus);
        Issue doneIssue = createIssueEntityWithIssueStatus(doneStatus);

        //create sprint
        Sprint activeSprint = sprintRepository.save(createSprintEntity(defaultScrumProject, Boolean.TRUE));

        // assign sprint to issues
        inProgressIssue.setSprint(activeSprint);
        doneIssue.setSprint(activeSprint);
        issueRepository.save(inProgressIssue);
        issueRepository.save(doneIssue);

        // locate issues in backlog and sprint
        Backlog backlog = defaultScrumProject.getBacklog();
        backlog.setIssues(new HashSet<>(Set.of(inProgressIssue, doneIssue)));
        backlogRepository.save(backlog);
        activeSprint.setSprintIssues(new HashSet<>(Set.of(inProgressIssue, doneIssue)));
        sprintRepository.save(activeSprint);

        // this returned object is only for this method purpose
        return new SprintWithIssues(doneIssue, inProgressIssue, activeSprint);
    }

    private record SprintWithIssues(Issue doneIssue, Issue otherIssue, Sprint sprint){}
}
