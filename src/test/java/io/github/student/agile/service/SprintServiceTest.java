package io.github.student.agile.service;

import io.github.student.agile.builder.SprintBuilder;
import io.github.student.agile.exception.definition.BusinessRuleException;
import io.github.student.agile.config.TestConfiguration;
import io.github.student.agile.exception.definition.BusinessRuleException;
import io.github.student.agile.exception.definition.NullIdentifierException;
import io.github.student.agile.exception.definition.ResourceNotFoundException;
import io.github.student.agile.resource.domain.Backlog;
import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.IssueStatus;
import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.dto.SprintDTO;
import io.github.student.agile.resource.repository.BacklogRepository;
import io.github.student.agile.resource.repository.IssueRepository;
import io.github.student.agile.resource.repository.IssueStatusRepository;
import io.github.student.agile.resource.repository.ProjectRepository;
import io.github.student.agile.resource.repository.SprintRepository;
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

import java.time.LocalTime;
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
import static io.github.student.agile.builder.SprintBuilder.createFinishedSprintEntity;
import static io.github.student.agile.builder.SprintBuilder.createSprint;
import static io.github.student.agile.builder.SprintBuilder.createSprintEntity;
import static io.github.student.agile.builder.UserBuilder.createCurrentLoggedInUser;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.ACTIVE_SPRINT_EXISTS;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.DONE_ISSUE_CANNOT_BE_ADDED_TO_SPRINT;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.EMPTY_SPRINT;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.ISSUE_ALREADY_HAS_SPRINT;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.ISSUE_DOES_NOT_EXISTS;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.NO_ACTIVE_SPRINT_IN_PROJECT;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.NULL_IDENTIFIER;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.PROJECT_DOES_NOT_EXISTS;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.SPRINT_ALREADY_FINISHED;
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
@Transactional
public class SprintServiceTest {

    private static final String UPDATED_SPRINT_NAME = "Updated sprint name";
    private static final String UPDATED_SPRINT_GOAL = "Updated sprint goal";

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
        Exception exception = assertThrows(ResourceNotFoundException.class, () -> sprintService.getActiveSprint(fakeProjectID));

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
        Exception exception = assertThrows(BusinessRuleException.class, () -> sprintService.createSprint(createSprint(defaultScrumProject.getId())));

        //then
        assertEquals(SPRINT_NAME_NOT_UNIQUE, exception.getMessage());
    }

    @Test
    public void createSprint_throwsProjectDoesNotExistsExceptionTest() {

        //given
        Integer fakeProjectID = defaultScrumProject.getId() + 1;
        SprintDTO sprintDTO = createSprint(fakeProjectID);

        //when
        Exception exception = Assertions.assertThrows(ResourceNotFoundException.class, () -> sprintService.createSprint(sprintDTO));

        //then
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
        Exception exception = assertThrows(ResourceNotFoundException.class, () -> sprintService.addIssueToSprint(fakeIssueID, null));

        //then
        assertEquals(ISSUE_DOES_NOT_EXISTS, exception.getMessage());
    }

    @Test
    public void addIssueToSprint_throwsSprintDoesNotExistsExceptionTest() {

        //given
        Integer issueID = issueRepository.save(createIssueEntity()).getId();
        Integer fakeSprintID = -10;

        //when
        Exception exception = assertThrows(ResourceNotFoundException.class, () -> sprintService.addIssueToSprint(issueID, fakeSprintID));

        //then
        assertEquals(SPRINT_DOES_NOT_EXISTS, exception.getMessage());
    }

    @Test
    public void addIssueToSprint_throwsIssueAlreadyHasSprintExceptionTest() {

        //given
        Sprint sprint = sprintRepository.save(createSprintEntity(defaultScrumProject, Boolean.FALSE));
        Issue issue = issueRepository.save(createIssueEntityWithSprint(sprint));

        //when
        Exception exception = assertThrows(BusinessRuleException.class, () -> sprintService.addIssueToSprint(issue.getId(), sprint.getId()));

        //then
        assertEquals(ISSUE_ALREADY_HAS_SPRINT, exception.getMessage());
    }

    @Test
    public void addIssueToSprint_throwsDoneIssueCannotBeAddedExceptionTest() {

        //given
        Sprint sprint = sprintRepository.save(createSprintEntity(defaultScrumProject, Boolean.FALSE));
        IssueStatus doneStatus = issueStatusRepository.getReferenceById(DONE.getStatusID());
        Issue doneIssue = issueRepository.save(createIssueEntityWithIssueStatus(doneStatus));

        //when
        Exception exception = assertThrows(BusinessRuleException.class, () -> sprintService.addIssueToSprint(doneIssue.getId(), sprint.getId()));

        //then
        assertEquals(DONE_ISSUE_CANNOT_BE_ADDED_TO_SPRINT, exception.getMessage());
        assertNull(issueRepository.findById(doneIssue.getId()).orElseThrow().getSprint());
    }

    @Test
    public void stopSprint_doneIssueCannotBeAddedToNextSprintTest() {

        //given: after the stop the DONE issue stays DONE and has no sprint
        Issue doneIssue = prepareSprintWithIssuesToStop().doneIssue();
        sprintService.stopSprint(defaultScrumProject.getId());

        SprintDTO nextSprintDTO = createSprint(defaultScrumProject.getId());
        nextSprintDTO.setName("Next sprint");
        SprintDTO nextSprint = sprintService.createSprint(nextSprintDTO);

        //when
        Exception exception = assertThrows(BusinessRuleException.class, () -> sprintService.addIssueToSprint(doneIssue.getId(), nextSprint.getId()));

        //then
        assertEquals(DONE_ISSUE_CANNOT_BE_ADDED_TO_SPRINT, exception.getMessage());
        assertNull(issueRepository.findById(doneIssue.getId()).orElseThrow().getSprint());
    }

    @Test
    public void startSprint_happyPathTest() {

        //given
        Sprint sprint = sprintRepository.save(createSprintEntity(defaultScrumProject, Boolean.FALSE));
        Issue issue = issueRepository.save(createIssueEntityWithSprint(sprint));
        sprint.setSprintIssues(new HashSet<>(List.of(issue)));
        sprintRepository.save(sprint);

        //when
        ZonedDateTime beforeStart = ZonedDateTime.now();
        sprintService.startSprint(sprint.getId());
        boolean existsActiveSprint = sprintRepository.findByActiveAndProject(Boolean.TRUE, defaultScrumProject).isPresent() ? sprintRepository.findByActiveAndProject(Boolean.TRUE, defaultScrumProject).get().getActive() : false;
        Sprint startedSprint = sprintRepository.findById(sprint.getId()).orElseThrow();

        //then
        assertTrue(existsActiveSprint);
        assertNotNull(startedSprint.getStartedAt());
        assertFalse(startedSprint.getStartedAt().isBefore(beforeStart));
        assertNull(startedSprint.getEndDate());
    }

    @Test
    public void startSprint_throwsActiveSprintAlreadyExistsExceptionTest() {

        //given
        sprintRepository.save(createSprintEntity(defaultScrumProject, Boolean.TRUE));
        Integer unactivatedSprintID = sprintRepository.save(createSprintEntity(defaultScrumProject, Boolean.FALSE)).getId();

        //when
        Exception exception = assertThrows(BusinessRuleException.class, () -> sprintService.startSprint(unactivatedSprintID));

        //then
        assertEquals(ACTIVE_SPRINT_EXISTS, exception.getMessage());
    }

    @Test
    public void startSprint_throwsSprintDoesNotExistsExceptionTest() {

        //given
        Integer fakeSprintID = -10;

        //when
        Exception exception = assertThrows(ResourceNotFoundException.class, () -> sprintService.startSprint(fakeSprintID));

        //then
        assertEquals(SPRINT_DOES_NOT_EXISTS, exception.getMessage());
    }

    @Test
    public void startSprint_throwsEmptySprintExceptionTest() {

        //given
        Integer sprintWithoutIssuesID = sprintRepository.save(createSprintEntity(defaultScrumProject, Boolean.FALSE)).getId();

        //when
        Exception exception = assertThrows(BusinessRuleException.class, () -> sprintService.startSprint(sprintWithoutIssuesID));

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
        Exception exception = assertThrows(BusinessRuleException.class, () -> sprintService.startSprint(sprint.getId()));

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
        ZonedDateTime beforeStop = ZonedDateTime.now();
        sprintService.stopSprint(defaultScrumProject.getId());
        Sprint sprintAfterStopOperation = sprintRepository.findById(activeSprint.getId()).orElse(null);

        //then: issues are unassigned, uncompleted ones go back to TO_DO
        assertEquals(TO_DO.getStatusID(), inProgressIssue.getIssueStatus().getId());
        assertEquals(DONE.getStatusID(), doneIssue.getIssueStatus().getId());
        assertNull(inProgressIssue.getSprint());
        assertNull(doneIssue.getSprint());

        //then: the finished sprint is kept
        assertNotNull(sprintAfterStopOperation);
        assertFalse(sprintAfterStopOperation.getActive());
        assertTrue(sprintAfterStopOperation.getIsDone());
        assertNotNull(sprintAfterStopOperation.getEndDate());
        assertFalse(sprintAfterStopOperation.getEndDate().isBefore(beforeStop));
        assertTrue(sprintAfterStopOperation.getSprintIssues().isEmpty());
    }

    @Test
    public void stopSprint_finishedSprintIsNotOfferedForPlanningTest() {

        //given
        Sprint activeSprint = prepareSprintWithIssuesToStop().sprint();

        //when
        sprintService.stopSprint(defaultScrumProject.getId());
        List<SprintDTO> nonActivatedSprints = sprintService.getAllNonActivatedSprints(defaultScrumProject.getId());

        //then
        assertTrue(nonActivatedSprints.stream().noneMatch(sprint -> sprint.getId().equals(activeSprint.getId())));
        assertNull(sprintService.getActiveSprint(defaultScrumProject.getId()));
    }

    @Test
    public void stopSprint_uncompletedIssueCanBePlannedInNextSprintTest() {

        //given
        Issue uncompletedIssue = prepareSprintWithIssuesToStop().otherIssue();
        sprintService.stopSprint(defaultScrumProject.getId());

        SprintDTO nextSprintDTO = createSprint(defaultScrumProject.getId());
        nextSprintDTO.setName("Next sprint");
        SprintDTO nextSprint = sprintService.createSprint(nextSprintDTO);

        //when
        sprintService.addIssueToSprint(uncompletedIssue.getId(), nextSprint.getId());

        //then
        assertEquals(nextSprint.getId(), issueRepository.findById(uncompletedIssue.getId()).orElseThrow().getSprint().getId());
    }

    @Test
    public void createSprint_rejectsNameOfFinishedSprintTest() {

        //given
        Sprint finishedSprint = prepareSprintWithIssuesToStop().sprint();
        sprintService.stopSprint(defaultScrumProject.getId());

        SprintDTO sprintWithSameName = createSprint(defaultScrumProject.getId());
        sprintWithSameName.setName(finishedSprint.getName());

        //when
        Exception exception = assertThrows(RuntimeException.class, () -> sprintService.createSprint(sprintWithSameName));

        //then
        assertEquals(SPRINT_NAME_NOT_UNIQUE, exception.getMessage());
    }

    @Test
    public void stopSprint_throwsProjectDoesNotExistsExceptionTest() {

        //given
        Integer fakeProjectID = -10;

        //when
        Exception exception = assertThrows(ResourceNotFoundException.class, () -> sprintService.stopSprint(fakeProjectID));

        //then
        assertEquals(PROJECT_DOES_NOT_EXISTS, exception.getMessage());
    }

    @Test
    public void stopSprint_throwsThereIsNoActiveSprintExceptionTest() {

        //given
        sprintRepository.save(createSprintEntity(defaultScrumProject, Boolean.FALSE));

        //when
        Exception exception = assertThrows(BusinessRuleException.class, () -> sprintService.stopSprint(defaultScrumProject.getId()));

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
        Exception exception = assertThrows(ResourceNotFoundException.class, () -> sprintService.deleteSprint(fakeSprintID));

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
        Exception exception = assertThrows(ResourceNotFoundException.class, () -> sprintService.deleteIssueFromSprint(fakeSprintID, null));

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
        Exception exception = assertThrows(ResourceNotFoundException.class, () -> sprintService.deleteIssueFromSprint(sprint.getId(), fakeIssueID));

        //then
        assertEquals(ISSUE_DOES_NOT_EXISTS, exception.getMessage());
    }

    @Test
    public void getAllNonActivatedSprints_returnsOnlyPlannedSprintsTest() {

        //given
        Sprint plannedSprint = sprintRepository.save(createSprintEntity(defaultScrumProject, Boolean.FALSE));
        sprintRepository.save(createSprintEntity(defaultScrumProject, Boolean.TRUE));
        Sprint finishedSprint = createSprintEntity(defaultScrumProject, Boolean.FALSE);
        finishedSprint.setIsDone(Boolean.TRUE);
        sprintRepository.save(finishedSprint);

        //when
        List<SprintDTO> actual = sprintService.getAllNonActivatedSprints(defaultScrumProject.getId());

        //then
        assertEquals(1, actual.size());
        assertEquals(plannedSprint.getId(), actual.get(0).getId());
        assertEquals(Boolean.FALSE, actual.get(0).getActive());
    }

    @Test
    public void getAllNonActivatedSprints_returnsOnlySprintsOfGivenProjectTest() {

        //given
        Project anotherProject = projectRepository.save(createProjectEntity());
        sprintRepository.save(createSprintEntity(anotherProject, Boolean.FALSE));

        //when
        List<SprintDTO> actual = sprintService.getAllNonActivatedSprints(defaultScrumProject.getId());

        //then
        assertTrue(actual.isEmpty());
    }

    @Test
    public void getAllNonActivatedSprints_throwsProjectDoesNotExistsExceptionTest() {

        //given
        Integer fakeProjectID = -10;

        //when
        Exception exception = assertThrows(ResourceNotFoundException.class, () -> sprintService.getAllNonActivatedSprints(fakeProjectID));

        //then
        assertEquals(PROJECT_DOES_NOT_EXISTS, exception.getMessage());
    }

    @Test
    public void updateSprint_happyPathTest() {

        //given
        Sprint sprint = sprintRepository.save(createSprintEntity(defaultScrumProject, Boolean.FALSE));
        ZonedDateTime newStartTime = SprintBuilder.SPRINT_START_TIME.plusDays(7);
        SprintDTO update = prepareSprintUpdate(sprint, UPDATED_SPRINT_NAME, newStartTime);

        //when
        SprintDTO actual = sprintService.updateSprint(update);
        Sprint actualEntity = sprintRepository.findById(sprint.getId()).orElseThrow();

        //then
        assertEquals(sprint.getId(), actual.getId());
        assertEquals(UPDATED_SPRINT_NAME, actual.getName());
        assertEquals(UPDATED_SPRINT_GOAL, actual.getSprintGoal());
        assertEquals(newStartTime, actual.getStartTime());
        assertEquals(UPDATED_SPRINT_NAME, actualEntity.getName());
        assertEquals(UPDATED_SPRINT_GOAL, actualEntity.getSprintGoal());
        assertEquals(newStartTime, actualEntity.getStartDate());
    }

    @Test
    public void updateSprint_keepingSameNameDoesNotViolateUniquenessTest() {

        //given
        Sprint sprint = sprintRepository.save(createSprintEntity(defaultScrumProject, Boolean.FALSE));
        SprintDTO update = prepareSprintUpdate(sprint, SPRINT_NAME, sprint.getStartDate());

        //when
        SprintDTO actual = sprintService.updateSprint(update);

        //then
        assertEquals(SPRINT_NAME, actual.getName());
        assertEquals(UPDATED_SPRINT_GOAL, actual.getSprintGoal());
    }

    @Test
    public void updateSprint_throwsSprintNameIsNotUniqueExceptionTest() {

        //given
        sprintRepository.save(createSprintEntity(defaultScrumProject, Boolean.FALSE));
        Sprint anotherSprint = createSprintEntity(defaultScrumProject, Boolean.FALSE);
        anotherSprint.setName(UPDATED_SPRINT_NAME);
        sprintRepository.save(anotherSprint);
        SprintDTO update = prepareSprintUpdate(anotherSprint, SPRINT_NAME, anotherSprint.getStartDate());

        //when
        Exception exception = assertThrows(BusinessRuleException.class, () -> sprintService.updateSprint(update));

        //then
        assertEquals(SPRINT_NAME_NOT_UNIQUE, exception.getMessage());
        assertEquals(UPDATED_SPRINT_NAME, sprintRepository.findById(anotherSprint.getId()).orElseThrow().getName());
    }

    @Test
    public void updateSprint_allowsNameUsedInAnotherProjectTest() {

        //given
        Project anotherProject = projectRepository.save(createProjectEntity());
        Sprint sprintOfAnotherProject = createSprintEntity(anotherProject, Boolean.FALSE);
        sprintOfAnotherProject.setName(UPDATED_SPRINT_NAME);
        sprintRepository.save(sprintOfAnotherProject);
        Sprint sprint = sprintRepository.save(createSprintEntity(defaultScrumProject, Boolean.FALSE));
        SprintDTO update = prepareSprintUpdate(sprint, UPDATED_SPRINT_NAME, sprint.getStartDate());

        //when
        SprintDTO actual = sprintService.updateSprint(update);

        //then
        assertEquals(UPDATED_SPRINT_NAME, actual.getName());
    }

    @Test
    public void updateSprint_throwsProjectDoesNotExistsExceptionTest() {

        //given
        Sprint sprint = sprintRepository.save(createSprintEntity(defaultScrumProject, Boolean.FALSE));
        SprintDTO update = prepareSprintUpdate(sprint, UPDATED_SPRINT_NAME, sprint.getStartDate());
        update.setProjectID(-10);

        //when
        Exception exception = assertThrows(ResourceNotFoundException.class, () -> sprintService.updateSprint(update));

        //then
        assertEquals(PROJECT_DOES_NOT_EXISTS, exception.getMessage());
    }

    @Test
    public void updateSprint_throwsSprintDoesNotExistsExceptionTest() {

        //given
        Sprint sprint = sprintRepository.save(createSprintEntity(defaultScrumProject, Boolean.FALSE));
        SprintDTO update = prepareSprintUpdate(sprint, UPDATED_SPRINT_NAME, sprint.getStartDate());
        update.setId(-10);

        //when
        Exception exception = assertThrows(ResourceNotFoundException.class, () -> sprintService.updateSprint(update));

        //then
        assertEquals(SPRINT_DOES_NOT_EXISTS, exception.getMessage());
    }

    @Test
    public void startSprint_throwsNullIdentifierExceptionTest() {

        //when
        Exception exception = assertThrows(NullIdentifierException.class, () -> sprintService.startSprint(null));

        //then
        assertEquals(NULL_IDENTIFIER, exception.getMessage());
    }

    @Test
    public void startSprint_setsStartDateWhenItIsMissingTest() {

        //given
        Sprint sprint = saveSprintWithIssue(null);
        ZonedDateTime beforeStart = ZonedDateTime.now();

        //when
        sprintService.startSprint(sprint.getId());
        Sprint actual = sprintRepository.findById(sprint.getId()).orElseThrow();

        //then
        assertTrue(actual.getActive());
        assertNotNull(actual.getStartDate());
        assertFalse(actual.getStartDate().isBefore(beforeStart));
    }

    @Test
    public void startSprint_allowsStartDateLaterTodayTest() {

        //given
        ZonedDateTime laterToday = ZonedDateTime.now().with(LocalTime.of(23, 59, 59));
        Sprint sprint = saveSprintWithIssue(laterToday);

        //when
        sprintService.startSprint(sprint.getId());
        Sprint actual = sprintRepository.findById(sprint.getId()).orElseThrow();

        //then
        assertTrue(actual.getActive());
        assertEquals(laterToday, actual.getStartDate());
    }

    @Test
    public void startSprint_finishedSprint_throwsSprintAlreadyFinishedExceptionTest() {

        //given: a finished sprint with an issue, so that only the "finished" rule can block the start
        Sprint finishedSprint = sprintRepository.save(createFinishedSprintEntity(defaultScrumProject));
        Issue issue = issueRepository.save(createIssueEntityWithSprint(finishedSprint));
        finishedSprint.setSprintIssues(new HashSet<>(List.of(issue)));
        sprintRepository.save(finishedSprint);

        //when
        Exception exception = assertThrows(BusinessRuleException.class, () -> sprintService.startSprint(finishedSprint.getId()));

        //then
        assertEquals(SPRINT_ALREADY_FINISHED, exception.getMessage());
        Sprint sprintAfter = sprintRepository.findById(finishedSprint.getId()).orElseThrow();
        assertFalse(sprintAfter.getActive());
        assertTrue(sprintAfter.getIsDone());
    }

    @Test
    public void updateSprint_finishedSprint_throwsSprintAlreadyFinishedExceptionTest() {

        //given
        Sprint finishedSprint = sprintRepository.save(createFinishedSprintEntity(defaultScrumProject));
        SprintDTO update = createSprint(defaultScrumProject.getId());
        update.setId(finishedSprint.getId());
        update.setName("Renamed finished sprint");
        update.setSprintGoal("Changed goal");

        //when
        Exception exception = assertThrows(BusinessRuleException.class, () -> sprintService.updateSprint(update));

        //then
        assertEquals(SPRINT_ALREADY_FINISHED, exception.getMessage());
        Sprint sprintAfter = sprintRepository.findById(finishedSprint.getId()).orElseThrow();
        assertEquals(SPRINT_NAME, sprintAfter.getName());
        assertEquals(SprintBuilder.SPRINT_GOAL, sprintAfter.getSprintGoal());
    }

    @Test
    public void deleteSprint_finishedSprint_throwsSprintAlreadyFinishedExceptionTest() {

        //given
        Integer finishedSprintID = sprintRepository.save(createFinishedSprintEntity(defaultScrumProject)).getId();

        //when
        Exception exception = assertThrows(BusinessRuleException.class, () -> sprintService.deleteSprint(finishedSprintID));

        //then
        assertEquals(SPRINT_ALREADY_FINISHED, exception.getMessage());
        assertTrue(sprintRepository.existsById(finishedSprintID));
    }

    @Test
    public void addIssueToSprint_finishedSprint_throwsSprintAlreadyFinishedExceptionTest() {

        //given
        Integer finishedSprintID = sprintRepository.save(createFinishedSprintEntity(defaultScrumProject)).getId();
        Integer issueID = issueRepository.save(createIssueEntity()).getId();

        //when
        Exception exception = assertThrows(BusinessRuleException.class, () -> sprintService.addIssueToSprint(issueID, finishedSprintID));

        //then
        assertEquals(SPRINT_ALREADY_FINISHED, exception.getMessage());
        assertNull(issueRepository.findById(issueID).orElseThrow().getSprint());
        assertTrue(sprintRepository.findById(finishedSprintID).orElseThrow().getSprintIssues().isEmpty());
    }

    @Test
    public void deleteIssueFromSprint_finishedSprint_throwsSprintAlreadyFinishedExceptionTest() {

        //given: an issue linked to the finished sprint, so that only the "finished" rule can block the removal
        Sprint finishedSprint = sprintRepository.save(createFinishedSprintEntity(defaultScrumProject));
        Issue issue = issueRepository.save(createIssueEntityWithSprint(finishedSprint));
        finishedSprint.setSprintIssues(new HashSet<>(Sets.newSet(issue)));
        sprintRepository.save(finishedSprint);

        //when
        Exception exception = assertThrows(BusinessRuleException.class, () -> sprintService.deleteIssueFromSprint(finishedSprint.getId(), issue.getId()));

        //then
        assertEquals(SPRINT_ALREADY_FINISHED, exception.getMessage());
        assertEquals(finishedSprint.getId(), issueRepository.findById(issue.getId()).orElseThrow().getSprint().getId());
    }

    private Sprint saveSprintWithIssue(ZonedDateTime startDate) {
        Sprint sprint = createSprintEntity(defaultScrumProject, Boolean.FALSE);
        sprint.setStartDate(startDate);
        sprintRepository.save(sprint);
        Issue issue = issueRepository.save(createIssueEntityWithSprint(sprint));
        sprint.setSprintIssues(new HashSet<>(List.of(issue)));
        return sprintRepository.save(sprint);
    }

    private SprintDTO prepareSprintUpdate(Sprint sprint, String name, ZonedDateTime startTime) {
        return SprintDTO.builder()
                .id(sprint.getId())
                .name(name)
                .sprintGoal(UPDATED_SPRINT_GOAL)
                .startTime(startTime)
                .projectID(defaultScrumProject.getId())
                .build();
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

        // assign project and sprint to issues
        inProgressIssue.setProjectID(defaultScrumProject.getId());
        doneIssue.setProjectID(defaultScrumProject.getId());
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
