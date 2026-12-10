package io.github.student.agile.sprint;

import io.github.student.agile.common.exception.BusinessRuleException;
import io.github.student.agile.common.exception.NullIdentifierException;
import io.github.student.agile.dictionary.IssueStatus;
import io.github.student.agile.dictionary.IssueStatusID;
import io.github.student.agile.dictionary.IssueStatusRepository;
import io.github.student.agile.issue.AuditRevisionEntity;
import io.github.student.agile.issue.Issue;
import io.github.student.agile.issue.IssueRepository;
import io.github.student.agile.project.Project;
import io.github.student.agile.project.ProjectRepository;
import jakarta.persistence.EntityManager;
import org.hibernate.envers.AuditReader;
import org.hibernate.envers.AuditReaderFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.function.Executable;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.ZonedDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static io.github.student.agile.common.exception.ExceptionMessages.ACTIVE_SPRINT_EXISTS;
import static io.github.student.agile.common.exception.ExceptionMessages.EMPTY_SPRINT;
import static io.github.student.agile.common.exception.ExceptionMessages.ISSUE_ALREADY_HAS_SPRINT;
import static io.github.student.agile.common.exception.ExceptionMessages.ISSUE_DOES_NOT_EXISTS;
import static io.github.student.agile.common.exception.ExceptionMessages.NO_ACTIVE_SPRINT_IN_PROJECT;
import static io.github.student.agile.common.exception.ExceptionMessages.PROJECT_DOES_NOT_EXISTS;
import static io.github.student.agile.common.exception.ExceptionMessages.SPRINT_ALREADY_STARTED;
import static io.github.student.agile.common.exception.ExceptionMessages.SPRINT_DOES_NOT_EXISTS;
import static io.github.student.agile.common.exception.ExceptionMessages.SPRINT_END_DATE_BEFORE_START_DATE;
import static io.github.student.agile.common.exception.ExceptionMessages.SPRINT_NAME_NOT_UNIQUE;
import static io.github.student.agile.common.exception.ExceptionMessages.SPRINT_START_DATE_IN_THE_FUTURE;
import static io.github.student.agile.dictionary.IssueStatusID.DONE;
import static io.github.student.agile.dictionary.IssueStatusID.IN_PROGRESS;
import static io.github.student.agile.dictionary.IssueStatusID.TO_DO;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SprintServiceTest {

    private static final int PROJECT_ID = 3;
    private static final int SPRINT_ID = 7;
    private static final int ISSUE_ID = 11;

    @Mock
    private SprintRepository sprintRepository;
    @Mock
    private IssueRepository issueRepository;
    @Mock
    private ProjectRepository projectRepository;
    @Mock
    private IssueStatusRepository issueStatusRepository;

    private SprintServiceImpl sprintService;
    private Project project;

    @BeforeEach
    void setUp() {
        sprintService = new SprintServiceImpl(sprintRepository, issueRepository, projectRepository, issueStatusRepository,
                new SprintDTOMapper(), null); // EntityManager only feeds AuditReaderFactory, which stopSprint tests mock statically
        project = Project.builder().id(PROJECT_ID).build();
    }

    // --- reading ---

    @Test
    void getActiveSprint_happyPathTest() {
        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.of(project));
        when(sprintRepository.findByActiveAndProject(true, project)).thenReturn(Optional.of(sprint(true)));

        SprintDTO active = sprintService.getActiveSprint(PROJECT_ID);

        assertEquals(SPRINT_ID, active.getId());
        assertTrue(active.getActive());
    }

    @Test
    void getActiveSprint_returnsNullWhenThereIsNoActiveSprint() {
        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.of(project));
        when(sprintRepository.findByActiveAndProject(true, project)).thenReturn(Optional.empty());

        assertNull(sprintService.getActiveSprint(PROJECT_ID));
    }

    @Test
    void getActiveSprint_throwsProjectDoesNotExistsExceptionText() {
        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.empty());

        assertMessage(PROJECT_DOES_NOT_EXISTS, () -> sprintService.getActiveSprint(PROJECT_ID));
    }

    @Test
    void getAllNonActivatedSprints_happyPathTest() {
        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.of(project));
        when(sprintRepository.findAllByActiveAndIsDoneAndProject(false, false, project))
                .thenReturn(Optional.of(List.of(sprint(false), sprint(false))));

        assertEquals(2, sprintService.getAllNonActivatedSprints(PROJECT_ID).size());
    }

    @Test
    void getAllNonActivatedSprints_returnsEmptyListTest() {
        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.of(project));
        when(sprintRepository.findAllByActiveAndIsDoneAndProject(false, false, project)).thenReturn(Optional.empty());

        assertTrue(sprintService.getAllNonActivatedSprints(PROJECT_ID).isEmpty());
    }

    // --- create and update ---

    @Test
    void createSprint_happyPathTest() {
        SprintDTO request = request(null, null);
        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.of(project));
        when(sprintRepository.existsByNameAndProject(request.getName(), project)).thenReturn(false);

        SprintDTO created = sprintService.createSprint(request);

        ArgumentCaptor<Sprint> saved = ArgumentCaptor.forClass(Sprint.class);
        verify(sprintRepository).save(saved.capture());
        assertEquals(request.getName(), created.getName());
        assertEquals(PROJECT_ID, created.getProjectID());
        assertFalse(saved.getValue().getActive());
        assertFalse(saved.getValue().getIsDone());
        assertTrue(saved.getValue().getSprintIssues().isEmpty());
    }

    @Test
    void createSprint_withValidEndDate_happyPathTest() {
        ZonedDateTime start = ZonedDateTime.parse("2026-12-01T09:00:00Z");
        SprintDTO request = request(start, start.plusDays(14));
        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.of(project));

        SprintDTO created = sprintService.createSprint(request);

        assertEquals(start.plusDays(14), created.getEndTime());
    }

    @Test
    void createSprint_allowsEqualStartAndEndDateTest() {
        ZonedDateTime start = ZonedDateTime.parse("2026-12-01T09:00:00Z");
        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.of(project));

        assertEquals(start, sprintService.createSprint(request(start, start)).getEndTime());
    }

    @Test
    void createSprint_throwsEndDateBeforeStartDateExceptionTest() {
        ZonedDateTime start = ZonedDateTime.parse("2026-12-01T09:00:00Z");
        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.of(project));

        assertMessage(SPRINT_END_DATE_BEFORE_START_DATE, () -> sprintService.createSprint(request(start, start.minusDays(1))));
        verify(sprintRepository, never()).save(any());
    }

    @Test
    void createSprint_throwsSprintNameIsNotUniqueExceptionTest() {
        SprintDTO request = request(null, null);
        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.of(project));
        when(sprintRepository.existsByNameAndProject(request.getName(), project)).thenReturn(true);

        assertMessage(SPRINT_NAME_NOT_UNIQUE, () -> sprintService.createSprint(request));
    }

    @Test
    void createSprint_throwsProjectDoesNotExistsExceptionTest() {
        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.empty());

        assertMessage(PROJECT_DOES_NOT_EXISTS, () -> sprintService.createSprint(request(null, null)));
    }

    @Test
    void updateSprintTest() {
        Sprint existing = sprint(false);
        SprintDTO request = request(null, null);
        request.setId(SPRINT_ID);
        request.setName("Renamed");
        request.setSprintGoal("New goal");
        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.of(project));
        when(sprintRepository.findById(SPRINT_ID)).thenReturn(Optional.of(existing));
        when(sprintRepository.existsByNameAndProject("Renamed", project)).thenReturn(false);

        SprintDTO updated = sprintService.updateSprint(request);

        assertEquals("Renamed", updated.getName());
        assertEquals("New goal", existing.getSprintGoal());
        verify(sprintRepository).save(existing);
    }

    @Test
    void updateSprint_throwsSprintNameIsNotUniqueExceptionTest() {
        SprintDTO request = request(null, null);
        request.setId(SPRINT_ID);
        request.setName("Taken");
        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.of(project));
        when(sprintRepository.findById(SPRINT_ID)).thenReturn(Optional.of(sprint(false)));
        when(sprintRepository.existsByNameAndProject("Taken", project)).thenReturn(true);

        assertMessage(SPRINT_NAME_NOT_UNIQUE, () -> sprintService.updateSprint(request));
    }

    @Test
    void updateSprint_throwsEndDateBeforeStartDateExceptionTest() {
        ZonedDateTime start = ZonedDateTime.parse("2026-12-01T09:00:00Z");
        SprintDTO request = request(start, start.minusDays(1));
        request.setId(SPRINT_ID);
        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.of(project));
        when(sprintRepository.findById(SPRINT_ID)).thenReturn(Optional.of(sprint(false)));

        assertMessage(SPRINT_END_DATE_BEFORE_START_DATE, () -> sprintService.updateSprint(request));
        verify(sprintRepository, never()).save(any());
    }

    @Test
    void updateSprint_throwsSprintDoesNotExistsExceptionTest() {
        SprintDTO request = request(null, null);
        request.setId(SPRINT_ID);
        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.of(project));
        when(sprintRepository.findById(SPRINT_ID)).thenReturn(Optional.empty());

        assertMessage(SPRINT_DOES_NOT_EXISTS, () -> sprintService.updateSprint(request));
    }

    // --- delete ---

    @Test
    void deleteSprint_emptySprint_happyPathTest() {
        Sprint existing = sprint(false);
        when(sprintRepository.findById(SPRINT_ID)).thenReturn(Optional.of(existing));

        sprintService.deleteSprint(SPRINT_ID);

        verify(issueRepository, never()).saveAll(any());
        verify(sprintRepository).deleteById(SPRINT_ID);
    }

    @Test
    void deleteSprint_withIssues_happyPathTest() {
        Sprint existing = sprint(false);
        Issue issue = issue(TO_DO);
        issue.setSprint(existing);
        existing.getSprintIssues().add(issue);
        when(sprintRepository.findById(SPRINT_ID)).thenReturn(Optional.of(existing));
        when(issueRepository.findAllBySprint(existing)).thenReturn(List.of(issue));

        sprintService.deleteSprint(SPRINT_ID);

        assertNull(issue.getSprint());
        assertTrue(existing.getSprintIssues().isEmpty());
        verify(issueRepository).saveAll(List.of(issue));
        verify(sprintRepository).deleteById(SPRINT_ID);
    }

    @Test
    void deleteSprint_throwsSprintDoesNotExistsExceptionTest() {
        when(sprintRepository.findById(SPRINT_ID)).thenReturn(Optional.empty());

        assertMessage(SPRINT_DOES_NOT_EXISTS, () -> sprintService.deleteSprint(SPRINT_ID));
    }

    // --- issues in sprint ---

    @Test
    void addIssueToSprint_happyPathTest() {
        Sprint existing = sprint(false);
        Issue issue = issue(TO_DO);
        issue.setProjectID(PROJECT_ID);
        when(issueRepository.findById(ISSUE_ID)).thenReturn(Optional.of(issue));
        when(sprintRepository.findById(SPRINT_ID)).thenReturn(Optional.of(existing));

        sprintService.addIssueToSprint(ISSUE_ID, SPRINT_ID);

        assertEquals(existing, issue.getSprint());
        assertTrue(existing.getSprintIssues().contains(issue));
        verify(sprintRepository).save(existing);
        verify(issueRepository).save(issue);
    }

    @Test
    void addIssueToSprint_createsIssueSetWhenSprintHasNoneTest() {
        Sprint existing = sprint(false);
        existing.setSprintIssues(null);
        Issue issue = issue(TO_DO);
        when(issueRepository.findById(ISSUE_ID)).thenReturn(Optional.of(issue));
        when(sprintRepository.findById(SPRINT_ID)).thenReturn(Optional.of(existing));

        sprintService.addIssueToSprint(ISSUE_ID, SPRINT_ID);

        assertEquals(Set.of(issue), existing.getSprintIssues());
    }

    @Test
    void addIssueToSprint_throwsIssueDoesNotExistsExceptionTest() {
        when(issueRepository.findById(ISSUE_ID)).thenReturn(Optional.empty());

        assertMessage(ISSUE_DOES_NOT_EXISTS, () -> sprintService.addIssueToSprint(ISSUE_ID, SPRINT_ID));
    }

    @Test
    void addIssueToSprint_throwsSprintDoesNotExistsExceptionTest() {
        when(issueRepository.findById(ISSUE_ID)).thenReturn(Optional.of(issue(TO_DO)));
        when(sprintRepository.findById(SPRINT_ID)).thenReturn(Optional.empty());

        assertMessage(SPRINT_DOES_NOT_EXISTS, () -> sprintService.addIssueToSprint(ISSUE_ID, SPRINT_ID));
    }

    @Test
    void addIssueToSprint_throwsIssueAlreadyHasSprintExceptionTest() {
        Issue issue = issue(TO_DO);
        issue.setSprint(sprint(true));
        when(issueRepository.findById(ISSUE_ID)).thenReturn(Optional.of(issue));
        when(sprintRepository.findById(SPRINT_ID)).thenReturn(Optional.of(sprint(false)));

        assertMessage(ISSUE_ALREADY_HAS_SPRINT, () -> sprintService.addIssueToSprint(ISSUE_ID, SPRINT_ID));
    }

    @Test
    void addIssueToSprint_throwsBusinessRuleExceptionWhenIssueBelongsToDifferentProjectTest() {
        Issue issue = issue(TO_DO);
        issue.setProjectID(PROJECT_ID + 1);
        when(issueRepository.findById(ISSUE_ID)).thenReturn(Optional.of(issue));
        when(sprintRepository.findById(SPRINT_ID)).thenReturn(Optional.of(sprint(false)));

        assertThrows(BusinessRuleException.class, () -> sprintService.addIssueToSprint(ISSUE_ID, SPRINT_ID));
        verify(issueRepository, never()).save(any());
    }

    @Test
    void deleteIssueFromSprint_happyPathTest() {
        Sprint existing = sprint(true);
        Issue issue = issue(TO_DO);
        issue.setSprint(existing);
        existing.getSprintIssues().add(issue);
        when(sprintRepository.findById(SPRINT_ID)).thenReturn(Optional.of(existing));
        when(issueRepository.findById(ISSUE_ID)).thenReturn(Optional.of(issue));

        sprintService.deleteIssueFromSprint(SPRINT_ID, ISSUE_ID);

        assertNull(issue.getSprint());
        assertTrue(existing.getSprintIssues().isEmpty());
        verify(issueRepository).save(issue);
    }

    @Test
    void deleteIssueFromSprint_throwsSprintDoesNotExistsExceptionTest() {
        when(sprintRepository.findById(SPRINT_ID)).thenReturn(Optional.empty());

        assertMessage(SPRINT_DOES_NOT_EXISTS, () -> sprintService.deleteIssueFromSprint(SPRINT_ID, ISSUE_ID));
    }

    @Test
    void deleteIssueFromSprint_throwsIssueDoesNotExistsExceptionTest() {
        when(sprintRepository.findById(SPRINT_ID)).thenReturn(Optional.of(sprint(true)));
        when(issueRepository.findById(ISSUE_ID)).thenReturn(Optional.empty());

        assertMessage(ISSUE_DOES_NOT_EXISTS, () -> sprintService.deleteIssueFromSprint(SPRINT_ID, ISSUE_ID));
    }

    // --- start ---

    @Test
    void startSprint_happyPathTest() {
        Sprint existing = sprintWithIssue();
        when(sprintRepository.findById(SPRINT_ID)).thenReturn(Optional.of(existing));
        when(sprintRepository.findByActiveAndProject(true, project)).thenReturn(Optional.empty());

        sprintService.startSprint(SPRINT_ID);

        assertTrue(existing.getActive());
        assertNotNull(existing.getStartDate());
        verify(sprintRepository).save(existing);
    }

    @Test
    void startSprint_keepsPlannedStartDateFromTodayTest() {
        Sprint existing = sprintWithIssue();
        ZonedDateTime today = ZonedDateTime.now();
        existing.setStartDate(today);
        when(sprintRepository.findById(SPRINT_ID)).thenReturn(Optional.of(existing));
        when(sprintRepository.findByActiveAndProject(true, project)).thenReturn(Optional.empty());

        sprintService.startSprint(SPRINT_ID);

        assertEquals(today, existing.getStartDate());
        assertTrue(existing.getActive());
    }

    @Test
    void startSprint_throwsNullIdentifierExceptionTest() {
        assertThrows(NullIdentifierException.class, () -> sprintService.startSprint(null));
    }

    @Test
    void startSprint_throwsActiveSprintAlreadyExistsExceptionTest() {
        when(sprintRepository.findById(SPRINT_ID)).thenReturn(Optional.of(sprintWithIssue()));
        when(sprintRepository.findByActiveAndProject(true, project)).thenReturn(Optional.of(sprint(true)));

        assertMessage(ACTIVE_SPRINT_EXISTS, () -> sprintService.startSprint(SPRINT_ID));
    }

    @Test
    void startSprint_throwsSprintDoesNotExistsExceptionTest() {
        when(sprintRepository.findById(SPRINT_ID)).thenReturn(Optional.empty());

        assertMessage(SPRINT_DOES_NOT_EXISTS, () -> sprintService.startSprint(SPRINT_ID));
    }

    @Test
    void startSprint_throwsEmptySprintExceptionTest() {
        when(sprintRepository.findById(SPRINT_ID)).thenReturn(Optional.of(sprint(false)));
        when(sprintRepository.findByActiveAndProject(true, project)).thenReturn(Optional.empty());

        assertMessage(EMPTY_SPRINT, () -> sprintService.startSprint(SPRINT_ID));
    }

    @Test
    void startSprint_throwsSprintAlreadyStartedExceptionTest() {
        Sprint existing = sprintWithIssue();
        existing.setActive(true);
        when(sprintRepository.findById(SPRINT_ID)).thenReturn(Optional.of(existing));
        when(sprintRepository.findByActiveAndProject(true, project)).thenReturn(Optional.empty());

        assertMessage(SPRINT_ALREADY_STARTED, () -> sprintService.startSprint(SPRINT_ID));
    }

    @Test
    void startSprint_throwsSprintStartDateInTheFutureExceptionTest() {
        Sprint existing = sprintWithIssue();
        existing.setStartDate(ZonedDateTime.now().plusDays(3));
        when(sprintRepository.findById(SPRINT_ID)).thenReturn(Optional.of(existing));
        when(sprintRepository.findByActiveAndProject(true, project)).thenReturn(Optional.empty());

        assertMessage(SPRINT_START_DATE_IN_THE_FUTURE, () -> sprintService.startSprint(SPRINT_ID));
        assertFalse(existing.getActive());
    }

    // --- stop ---

    @Test
    void stopSprint_happyPathTest() {
        Sprint active = sprint(true);
        Issue done = issue(DONE);
        Issue unfinished = issue(IN_PROGRESS);
        unfinished.setId(ISSUE_ID + 1);
        done.setSprint(active);
        unfinished.setSprint(active);
        active.getSprintIssues().addAll(Set.of(done, unfinished));
        ZonedDateTime revisionTime = ZonedDateTime.parse("2026-12-10T18:00:00Z");
        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.of(project));
        when(sprintRepository.findByActiveAndProject(true, project)).thenReturn(Optional.of(active));
        when(issueStatusRepository.findById(TO_DO.getStatusID())).thenReturn(Optional.of(status(TO_DO)));

        AuditReader reader = readerAt(revisionTime);
        try (MockedStatic<AuditReaderFactory> envers = mockStatic(AuditReaderFactory.class)) {
            envers.when(() -> AuditReaderFactory.get(ArgumentMatchers.<EntityManager>any())).thenReturn(reader);
            sprintService.stopSprint(PROJECT_ID);
        }

        assertFalse(active.getActive());
        assertTrue(active.getIsDone());
        assertEquals(revisionTime, active.getClosedAt());
        assertEquals(revisionTime, active.getEndDate());
        assertEquals(Set.of(done), active.getSprintIssues());
        assertNull(unfinished.getSprint());
        assertEquals(TO_DO.getStatusID(), unfinished.getIssueStatus().getId());
        assertEquals(active, done.getSprint());
        verify(issueRepository).save(unfinished);
        verify(sprintRepository).save(active);
    }

    @Test
    void stopSprint_keepsPlannedEndDateTest() {
        Sprint active = sprint(true);
        ZonedDateTime plannedEnd = ZonedDateTime.parse("2026-12-14T17:00:00Z");
        active.setEndDate(plannedEnd);
        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.of(project));
        when(sprintRepository.findByActiveAndProject(true, project)).thenReturn(Optional.of(active));

        AuditReader reader = readerAt(ZonedDateTime.parse("2026-12-10T18:00:00Z"));
        try (MockedStatic<AuditReaderFactory> envers = mockStatic(AuditReaderFactory.class)) {
            envers.when(() -> AuditReaderFactory.get(ArgumentMatchers.<EntityManager>any())).thenReturn(reader);
            sprintService.stopSprint(PROJECT_ID);
        }

        assertEquals(plannedEnd, active.getEndDate());
    }

    @Test
    void stopSprint_throwsProjectDoesNotExistsExceptionTest() {
        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.empty());

        assertMessage(PROJECT_DOES_NOT_EXISTS, () -> sprintService.stopSprint(PROJECT_ID));
    }

    @Test
    void stopSprint_throwsThereIsNoActiveSprintExceptionTest() {
        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.of(project));
        when(sprintRepository.findByActiveAndProject(true, project)).thenReturn(Optional.empty());

        assertMessage(NO_ACTIVE_SPRINT_IN_PROJECT, () -> sprintService.stopSprint(PROJECT_ID));
    }

    // --- helpers ---

    private AuditReader readerAt(ZonedDateTime time) {
        AuditRevisionEntity revision = new AuditRevisionEntity();
        revision.setChangedAt(time);
        AuditReader reader = mock(AuditReader.class);
        when(reader.getCurrentRevision(AuditRevisionEntity.class, true)).thenReturn(revision);
        return reader;
    }

    private Sprint sprint(boolean active) {
        return Sprint.builder().id(SPRINT_ID).name("Sprint 1").active(active).isDone(false)
                .project(project).sprintIssues(new HashSet<>()).build();
    }

    private Sprint sprintWithIssue() {
        Sprint sprint = sprint(false);
        sprint.getSprintIssues().add(issue(TO_DO));
        return sprint;
    }

    private SprintDTO request(ZonedDateTime start, ZonedDateTime end) {
        return SprintDTO.builder().name("Sprint 1").startTime(start).endTime(end).projectID(PROJECT_ID).build();
    }

    private static Issue issue(IssueStatusID statusID) {
        return Issue.builder().id(ISSUE_ID).name("Issue").issueStatus(status(statusID)).build();
    }

    private static IssueStatus status(IssueStatusID statusID) {
        IssueStatus status = new IssueStatus();
        status.setId(statusID.getStatusID());
        return status;
    }

    private static void assertMessage(String expected, Executable call) {
        assertEquals(expected, assertThrows(RuntimeException.class, call).getMessage());
    }
}
