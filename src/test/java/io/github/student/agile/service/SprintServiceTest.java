package io.github.student.agile.service;

import io.github.student.agile.builder.SprintBuilder;
import io.github.student.agile.config.TestConfiguration;
import io.github.student.agile.exception.definition.FinishedSprintModificationException;
import io.github.student.agile.exception.definition.IssueNotFoundException;
import io.github.student.agile.exception.definition.IssueNotInSprintException;
import io.github.student.agile.exception.definition.ProjectNotFoundException;
import io.github.student.agile.exception.definition.SprintNotFoundException;
import io.github.student.agile.resource.domain.Backlog;
import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.IssueStatus;
import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.domain.SprintIssueEvent;
import io.github.student.agile.resource.dto.SprintDTO;
import io.github.student.agile.resource.repository.BacklogRepository;
import io.github.student.agile.resource.repository.IssueRepository;
import io.github.student.agile.resource.repository.IssueStatusRepository;
import io.github.student.agile.resource.repository.ProjectRepository;
import io.github.student.agile.resource.repository.SprintIssueEventRepository;
import io.github.student.agile.resource.repository.SprintRepository;
import io.github.student.agile.resource.service.SprintService;
import io.github.student.agile.resource.service.UserService;
import jakarta.transaction.Transactional;
import org.apache.commons.lang3.RandomStringUtils;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.mockito.internal.util.collections.Sets;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;

import java.time.Clock;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static io.github.student.agile.builder.IssueBuilder.createIssueEntity;
import static io.github.student.agile.builder.IssueBuilder.createIssueEntityInProject;
import static io.github.student.agile.builder.IssueBuilder.createIssueEntityWithIssueStatus;
import static io.github.student.agile.builder.IssueBuilder.createIssueEntityWithSprint;
import static io.github.student.agile.builder.ProjectBuilder.createProjectEntity;
import static io.github.student.agile.builder.ProjectBuilder.createProjectEntityOfAnotherUser;
import static io.github.student.agile.builder.SprintBuilder.OTHER_SPRINT_NAME;
import static io.github.student.agile.builder.SprintBuilder.SPRINT_NAME;
import static io.github.student.agile.builder.SprintBuilder.SPRINT_START_TIME;
import static io.github.student.agile.builder.SprintBuilder.createFinishedSprintEntity;
import static io.github.student.agile.builder.SprintBuilder.createSprint;
import static io.github.student.agile.builder.SprintBuilder.createSprintEntity;
import static io.github.student.agile.builder.UserBuilder.createCurrentLoggedInUser;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.ACTIVE_SPRINT_EXISTS;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.EMPTY_SPRINT;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.FINISHED_SPRINT_IS_READ_ONLY;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.ISSUE_ALREADY_HAS_SPRINT;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.ISSUE_DOES_NOT_EXISTS;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.ISSUE_NOT_IN_SPRINT;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.NO_ACTIVE_SPRINT_IN_PROJECT;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.PROJECT_DOES_NOT_EXISTS;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.SPRINT_DOES_NOT_EXISTS;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.SPRINT_NAME_NOT_UNIQUE;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.SPRINT_START_DATE_IN_THE_FUTURE;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.DONE;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.IN_PROGRESS;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.TO_DO;
import static io.github.student.agile.resource.domain.dictionary.SprintIssueEventType.ADDED;
import static io.github.student.agile.resource.domain.dictionary.SprintIssueEventType.COMPLETED;
import static io.github.student.agile.resource.domain.dictionary.SprintIssueEventType.REMOVED;
import static io.github.student.agile.resource.domain.dictionary.SprintIssueEventType.SCOPE_AT_START;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(classes = TestConfiguration.class)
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
    private SprintIssueEventRepository sprintIssueEventRepository;

    @Autowired
    private Clock clock;

    @MockBean
    private UserService userService;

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
    public void addIssueToSprint_happyPathTest() {

        //given
        Integer sprintID = sprintRepository.save(createSprintEntity(defaultScrumProject, Boolean.FALSE)).getId();
        Integer issueID = issueRepository.save(createIssueEntityInProject(defaultScrumProject)).getId();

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

        //when
        sprintService.stopSprint(defaultScrumProject.getId());
        Sprint sprintAfterStopOperation = sprintRepository.findById(activeSprint.getId()).orElse(null);

        //then
        assertEquals(TO_DO.getStatusID(), inProgressIssue.getIssueStatus().getId());
        assertEquals(DONE.getStatusID(), doneIssue.getIssueStatus().getId());
        assertNull(inProgressIssue.getSprint());
        assertNull(doneIssue.getSprint());
        assertNotNull(sprintAfterStopOperation);
        assertTrue(sprintAfterStopOperation.isFinished());
    }

    @Test
    @DisplayName("given an active sprint, when the sprint is stopped, then it is kept as finished and not active")
    void shouldKeepSprintAsFinishedWhenSprintIsStopped() {
        Sprint activeSprint = prepareSprintWithIssuesToStop().sprint();

        sprintService.stopSprint(defaultScrumProject.getId());

        Sprint stopped = sprintRepository.findById(activeSprint.getId()).orElseThrow();
        assertTrue(stopped.isFinished());
        assertFalse(stopped.getActive());
    }

    @Test
    @DisplayName("given an active sprint, when the sprint is stopped, then its actual end is the current time")
    void shouldSetEndedAtWhenSprintIsStopped() {
        Sprint activeSprint = prepareSprintWithIssuesToStop().sprint();

        sprintService.stopSprint(defaultScrumProject.getId());

        Sprint stopped = sprintRepository.findById(activeSprint.getId()).orElseThrow();
        assertEquals(ZonedDateTime.now(clock), stopped.getEndedAt());
    }

    @Test
    @DisplayName("given a sprint ready to start, when the sprint is started, then its actual start is the current time")
    void shouldSetStartedAtWhenSprintIsStarted() {
        Sprint sprint = prepareSprintReadyToStart();

        sprintService.startSprint(sprint.getId());

        Sprint started = sprintRepository.findById(sprint.getId()).orElseThrow();
        assertEquals(ZonedDateTime.now(clock), started.getStartedAt());
    }

    @Test
    @DisplayName("given a sprint with a planned start date, when the sprint is started, then the planned start date is unchanged")
    void shouldKeepPlannedStartDateWhenSprintIsStarted() {
        Sprint sprint = prepareSprintReadyToStart();

        sprintService.startSprint(sprint.getId());

        Sprint started = sprintRepository.findById(sprint.getId()).orElseThrow();
        assertEquals(SPRINT_START_TIME, started.getStartDate());
    }

    @Test
    @DisplayName("given a finished sprint with an issue assigned, when starting it, then it is rejected as read-only")
    void shouldRejectStartingWhenSprintIsFinished() {
        Sprint finished = prepareFinishedSprintWithIssue();

        Exception exception = assertThrows(FinishedSprintModificationException.class, () -> sprintService.startSprint(finished.getId()));

        assertEquals(FINISHED_SPRINT_IS_READ_ONLY, exception.getMessage());
        assertFalse(finished.getActive());
    }

    @Test
    @DisplayName("given a finished sprint, when updating it, then it is rejected as read-only")
    void shouldRejectUpdatingWhenSprintIsFinished() {
        Sprint finished = sprintRepository.save(createFinishedSprintEntity(defaultScrumProject));
        SprintDTO changes = createSprint(defaultScrumProject.getId());
        changes.setId(finished.getId());
        changes.setName("Renamed finished sprint");

        Exception exception = assertThrows(FinishedSprintModificationException.class, () -> sprintService.updateSprint(changes));

        assertEquals(FINISHED_SPRINT_IS_READ_ONLY, exception.getMessage());
        assertEquals(SPRINT_NAME, finished.getName());
    }

    @Test
    @DisplayName("given a finished sprint, when deleting it, then it is rejected and the sprint is kept")
    void shouldRejectDeletingWhenSprintIsFinished() {
        Sprint finished = sprintRepository.save(createFinishedSprintEntity(defaultScrumProject));

        Exception exception = assertThrows(FinishedSprintModificationException.class, () -> sprintService.deleteSprint(finished.getId()));

        assertEquals(FINISHED_SPRINT_IS_READ_ONLY, exception.getMessage());
        assertTrue(sprintRepository.existsById(finished.getId()));
    }

    @Test
    @DisplayName("given a finished sprint and an issue without sprint, when adding the issue to it, then it is rejected and the issue stays without sprint")
    void shouldRejectAddingIssueWhenSprintIsFinished() {
        Sprint finished = sprintRepository.save(createFinishedSprintEntity(defaultScrumProject));
        Issue issue = issueRepository.save(createIssueEntityInProject(defaultScrumProject));

        Exception exception = assertThrows(FinishedSprintModificationException.class, () -> sprintService.addIssueToSprint(issue.getId(), finished.getId()));

        assertEquals(FINISHED_SPRINT_IS_READ_ONLY, exception.getMessage());
        assertNull(issue.getSprint());
    }

    @Test
    @DisplayName("given a finished sprint with an issue assigned, when removing the issue from it, then it is rejected and the issue stays assigned")
    void shouldRejectRemovingIssueWhenSprintIsFinished() {
        Sprint finished = prepareFinishedSprintWithIssue();
        Issue issue = finished.getSprintIssues().iterator().next();

        Exception exception = assertThrows(FinishedSprintModificationException.class, () -> sprintService.deleteIssueFromSprint(finished.getId(), issue.getId()));

        assertEquals(FINISHED_SPRINT_IS_READ_ONLY, exception.getMessage());
        assertEquals(finished.getId(), issue.getSprint().getId());
    }

    @Test
    @DisplayName("given a sprint ready to start with issues, when the sprint is started, then the scope at start is recorded for every issue at the actual start")
    void shouldRecordScopeAtStartForEveryIssueWhenSprintIsStarted() {
        Sprint sprint = prepareSprintReadyToStart();
        Issue issue = sprint.getSprintIssues().iterator().next();

        sprintService.startSprint(sprint.getId());

        assertThat(eventsOf(sprint))
                .extracting(SprintIssueEvent::getIssueId, SprintIssueEvent::getType, SprintIssueEvent::getEstimation, SprintIssueEvent::getOccurredAt)
                .containsExactly(tuple(issue.getId(), SCOPE_AT_START, issue.getEstimation(), ZonedDateTime.now(clock)));
    }

    @Test
    @DisplayName("given an active sprint and an issue without sprint, when the issue is added to the sprint, then an added event with its estimation is recorded")
    void shouldRecordAddedEventWhenIssueIsAddedToActiveSprint() {
        Sprint activeSprint = sprintRepository.save(createSprintEntity(defaultScrumProject, Boolean.TRUE));
        Issue issue = issueRepository.save(createIssueEntityInProject(defaultScrumProject));

        sprintService.addIssueToSprint(issue.getId(), activeSprint.getId());

        assertThat(eventsOf(activeSprint))
                .extracting(SprintIssueEvent::getIssueId, SprintIssueEvent::getType, SprintIssueEvent::getEstimation, SprintIssueEvent::getOccurredAt)
                .containsExactly(tuple(issue.getId(), ADDED, issue.getEstimation(), ZonedDateTime.now(clock)));
    }

    @Test
    @DisplayName("given a planned sprint and an issue without sprint, when the issue is added to the sprint, then no event is recorded")
    void shouldNotRecordEventWhenIssueIsAddedToPlannedSprint() {
        Sprint plannedSprint = sprintRepository.save(createSprintEntity(defaultScrumProject, Boolean.FALSE));
        Issue issue = issueRepository.save(createIssueEntityInProject(defaultScrumProject));

        sprintService.addIssueToSprint(issue.getId(), plannedSprint.getId());

        assertThat(eventsOf(plannedSprint)).isEmpty();
    }

    @Test
    @DisplayName("given an issue added to the active sprint and re-estimated later, when the issue is removed from the sprint, then the removed event carries the estimation from entering the scope")
    void shouldRecordRemovedEventWithEstimationAtEntryWhenIssueIsRemovedFromActiveSprint() {
        Sprint activeSprint = sprintRepository.save(createSprintEntity(defaultScrumProject, Boolean.TRUE));
        Issue issue = issueRepository.save(createIssueEntityInProject(defaultScrumProject));
        Integer estimationAtEntry = issue.getEstimation();
        sprintService.addIssueToSprint(issue.getId(), activeSprint.getId());
        issue.setEstimation(estimationAtEntry + 5);

        sprintService.deleteIssueFromSprint(activeSprint.getId(), issue.getId());

        assertThat(eventsOf(activeSprint))
                .extracting(SprintIssueEvent::getType, SprintIssueEvent::getEstimation)
                .containsExactly(tuple(ADDED, estimationAtEntry), tuple(REMOVED, estimationAtEntry));
    }

    @Test
    @DisplayName("given an issue in a planned sprint, when the issue is removed from the sprint, then no event is recorded")
    void shouldNotRecordEventWhenIssueIsRemovedFromPlannedSprint() {
        Sprint plannedSprint = prepareSprintReadyToStart();
        Issue issue = plannedSprint.getSprintIssues().iterator().next();

        sprintService.deleteIssueFromSprint(plannedSprint.getId(), issue.getId());

        assertThat(eventsOf(plannedSprint)).isEmpty();
    }

    @Test
    @DisplayName("given an active sprint with issues, when the sprint is stopped, then no event is recorded")
    void shouldNotRecordEventWhenSprintIsStopped() {
        Sprint activeSprint = prepareSprintWithIssuesToStop().sprint();

        sprintService.stopSprint(defaultScrumProject.getId());

        assertThat(eventsOf(activeSprint)).isEmpty();
    }

    @Test
    @DisplayName("given an issue assigned to sprint A, when removing it from sprint B, then it is rejected and the issue stays assigned to sprint A")
    void shouldRejectRemovingIssueWhenIssueBelongsToAnotherSprint() {
        Sprint sprintA = prepareSprintReadyToStart();
        Sprint sprintB = sprintRepository.save(createSprintEntity(defaultScrumProject, Boolean.FALSE));
        Issue issue = sprintA.getSprintIssues().iterator().next();

        Exception exception = assertThrows(IssueNotInSprintException.class, () -> sprintService.deleteIssueFromSprint(sprintB.getId(), issue.getId()));

        assertEquals(ISSUE_NOT_IN_SPRINT, exception.getMessage());
        assertEquals(sprintA.getId(), issue.getSprint().getId());
    }

    @Test
    @DisplayName("given an issue not assigned to any sprint, when removing it from sprint B, then it is rejected and the issue stays without sprint")
    void shouldRejectRemovingIssueWhenIssueHasNoSprint() {
        Sprint sprintB = sprintRepository.save(createSprintEntity(defaultScrumProject, Boolean.FALSE));
        Issue issue = issueRepository.save(createIssueEntityInProject(defaultScrumProject));

        Exception exception = assertThrows(IssueNotInSprintException.class, () -> sprintService.deleteIssueFromSprint(sprintB.getId(), issue.getId()));

        assertEquals(ISSUE_NOT_IN_SPRINT, exception.getMessage());
        assertNull(issue.getSprint());
    }

    @Test
    @DisplayName("given an issue assigned to sprint A, when removing it from sprint A, then the issue has no sprint")
    void shouldRemoveIssueFromSprintWhenIssueBelongsToThatSprint() {
        Sprint sprintA = prepareSprintReadyToStart();
        Issue issue = sprintA.getSprintIssues().iterator().next();

        sprintService.deleteIssueFromSprint(sprintA.getId(), issue.getId());

        assertNull(issue.getSprint());
        assertFalse(sprintA.getSprintIssues().contains(issue));
    }

    @Test
    @DisplayName("given an issue assigned to the active sprint, when removing it from another sprint, then it is rejected and no event is recorded")
    void shouldNotRecordEventWhenRemovingIssueFromSprintItDoesNotBelongTo() {
        Sprint activeSprint = sprintRepository.save(createSprintEntity(defaultScrumProject, Boolean.TRUE));
        Sprint plannedSprint = sprintRepository.save(createSprintEntity(defaultScrumProject, Boolean.FALSE));
        Issue issue = issueRepository.save(createIssueEntityWithSprint(activeSprint));

        assertThrows(IssueNotInSprintException.class, () -> sprintService.deleteIssueFromSprint(plannedSprint.getId(), issue.getId()));

        assertThat(sprintIssueEventRepository.findAll()).isEmpty();
    }

    @Test
    @DisplayName("given a sprint ready to start in a project of another user, when starting it, then it is rejected as not found and stays inactive")
    void shouldRejectStartingWhenUserIsNotProjectMember() {
        Sprint sprint = prepareSprintReadyToStartInProjectOfAnotherUser();

        assertThrows(SprintNotFoundException.class, () -> sprintService.startSprint(sprint.getId()));

        assertFalse(sprint.getActive());
    }

    @Test
    @DisplayName("given an active sprint in a project of another user, when stopping it, then it is rejected as not found and stays active")
    void shouldRejectStoppingWhenUserIsNotProjectMember() {
        Sprint sprint = prepareSprintReadyToStartInProjectOfAnotherUser();
        sprint.setActive(Boolean.TRUE);

        assertThrows(ProjectNotFoundException.class, () -> sprintService.stopSprint(sprint.getProject().getId()));

        assertTrue(sprint.getActive());
    }

    @Test
    @DisplayName("given a sprint of another user's project, when updating it through own project id, then it is rejected as not found and keeps its name")
    void shouldRejectUpdatingWhenSprintBelongsToProjectOfAnotherUser() {
        Sprint foreignSprint = prepareSprintReadyToStartInProjectOfAnotherUser();
        SprintDTO update = createSprint(defaultScrumProject.getId());
        update.setId(foreignSprint.getId());
        update.setName(OTHER_SPRINT_NAME);

        assertThrows(SprintNotFoundException.class, () -> sprintService.updateSprint(update));

        assertEquals(SPRINT_NAME, foreignSprint.getName());
    }

    @Test
    @DisplayName("given an issue of another user's project, when adding it to own sprint, then it is rejected as not found and the issue stays without sprint")
    void shouldRejectAddingIssueWhenIssueBelongsToProjectOfAnotherUser() {
        Sprint ownSprint = sprintRepository.save(createSprintEntity(defaultScrumProject, Boolean.FALSE));
        Project foreignProject = projectRepository.save(createProjectEntityOfAnotherUser());
        Issue foreignIssue = issueRepository.save(createIssueEntityInProject(foreignProject));

        Exception exception = assertThrows(IssueNotFoundException.class, () -> sprintService.addIssueToSprint(foreignIssue.getId(), ownSprint.getId()));

        assertEquals(ISSUE_DOES_NOT_EXISTS, exception.getMessage());
        assertNull(foreignIssue.getSprint());
    }

    @Test
    @DisplayName("given an issue in a sprint of another user's project, when removing it through own sprint, then it is rejected as not found and the issue stays assigned")
    void shouldRejectRemovingIssueWhenIssueBelongsToProjectOfAnotherUser() {
        Sprint ownSprint = sprintRepository.save(createSprintEntity(defaultScrumProject, Boolean.FALSE));
        Sprint foreignSprint = prepareSprintReadyToStartInProjectOfAnotherUser();
        Issue foreignIssue = foreignSprint.getSprintIssues().iterator().next();

        Exception exception = assertThrows(IssueNotFoundException.class, () -> sprintService.deleteIssueFromSprint(ownSprint.getId(), foreignIssue.getId()));

        assertEquals(ISSUE_DOES_NOT_EXISTS, exception.getMessage());
        assertEquals(foreignSprint.getId(), foreignIssue.getSprint().getId());
    }

    private Sprint prepareSprintReadyToStartInProjectOfAnotherUser() {
        Project project = projectRepository.save(createProjectEntityOfAnotherUser());
        Sprint sprint = sprintRepository.save(createSprintEntity(project, Boolean.FALSE));
        Issue issue = issueRepository.save(createIssueEntityWithSprint(sprint));
        sprint.setSprintIssues(new HashSet<>(Set.of(issue)));
        return sprintRepository.save(sprint);
    }

    @Test
    @DisplayName("given a sprint ready to start with an issue already done, when the sprint is started, then scope at start and completed are recorded for that issue")
    void shouldRecordCompletedEventWhenDoneIssueIsInScopeAtStart() {
        Sprint sprint = sprintRepository.save(createSprintEntity(defaultScrumProject, Boolean.FALSE));
        Issue doneIssue = issueRepository.save(doneIssueInSprint(sprint));
        sprint.setSprintIssues(new HashSet<>(Set.of(doneIssue)));

        sprintService.startSprint(sprint.getId());

        assertThat(eventsOf(sprint))
                .extracting(SprintIssueEvent::getIssueId, SprintIssueEvent::getType)
                .containsExactly(tuple(doneIssue.getId(), SCOPE_AT_START), tuple(doneIssue.getId(), COMPLETED));
    }

    @Test
    @DisplayName("given an active sprint and an issue already done, when the issue is added to the sprint, then added and completed are recorded")
    void shouldRecordCompletedEventWhenDoneIssueIsAddedToActiveSprint() {
        Sprint activeSprint = sprintRepository.save(createSprintEntity(defaultScrumProject, Boolean.TRUE));
        Issue doneIssue = issueRepository.save(doneIssueInSprint(null));

        sprintService.addIssueToSprint(doneIssue.getId(), activeSprint.getId());

        assertThat(eventsOf(activeSprint))
                .extracting(SprintIssueEvent::getType, SprintIssueEvent::getEstimation)
                .containsExactly(tuple(ADDED, doneIssue.getEstimation()), tuple(COMPLETED, doneIssue.getEstimation()));
    }

    private Issue doneIssueInSprint(Sprint sprint) {
        Issue issue = createIssueEntityWithIssueStatus(issueStatusRepository.getReferenceById(DONE.getStatusID()));
        issue.setProjectID(defaultScrumProject.getId());
        issue.setSprint(sprint);
        return issue;
    }

    private List<SprintIssueEvent> eventsOf(Sprint sprint) {
        return sprintIssueEventRepository.findAll().stream()
                .filter(event -> event.getSprintId().equals(sprint.getId()))
                .sorted(Comparator.comparing(SprintIssueEvent::getId))
                .toList();
    }

    private Sprint prepareSprintReadyToStart() {
        Sprint sprint = sprintRepository.save(createSprintEntity(defaultScrumProject, Boolean.FALSE));
        Issue issue = issueRepository.save(createIssueEntityWithSprint(sprint));
        sprint.setSprintIssues(new HashSet<>(Set.of(issue)));
        return sprintRepository.save(sprint);
    }

    private Sprint prepareFinishedSprintWithIssue() {
        Sprint finished = sprintRepository.save(createFinishedSprintEntity(defaultScrumProject));
        Issue issue = issueRepository.save(createIssueEntityWithSprint(finished));
        finished.setSprintIssues(new HashSet<>(Set.of(issue)));
        return sprintRepository.save(finished);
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
