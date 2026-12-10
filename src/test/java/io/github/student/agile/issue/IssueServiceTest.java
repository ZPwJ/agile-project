package io.github.student.agile.issue;

import io.github.student.agile.comment.CommentService;
import io.github.student.agile.common.exception.BusinessRuleException;
import io.github.student.agile.common.exception.NullIdentifierException;
import io.github.student.agile.dictionary.IssuePriority;
import io.github.student.agile.dictionary.IssuePriorityRepository;
import io.github.student.agile.dictionary.IssueStatus;
import io.github.student.agile.dictionary.IssueStatusID;
import io.github.student.agile.dictionary.IssueStatusRepository;
import io.github.student.agile.dictionary.IssueType;
import io.github.student.agile.dictionary.IssueTypeRepository;
import io.github.student.agile.project.Backlog;
import io.github.student.agile.project.BacklogRepository;
import io.github.student.agile.project.Project;
import io.github.student.agile.project.ProjectRepository;
import io.github.student.agile.sprint.Sprint;
import io.github.student.agile.sprint.SprintRepository;
import io.github.student.agile.user.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static io.github.student.agile.builder.IssueBuilder.OTHER_ISSUE_DESCRIPTION;
import static io.github.student.agile.builder.IssueBuilder.OTHER_ISSUE_ESTIMATION;
import static io.github.student.agile.builder.IssueBuilder.OTHER_ISSUE_NAME;
import static io.github.student.agile.builder.IssueBuilder.createDefaultIssue;
import static io.github.student.agile.builder.IssueBuilder.createIssueWithFakeIssuePriorityID;
import static io.github.student.agile.builder.IssueBuilder.createIssueWithFakeIssueTypeID;
import static io.github.student.agile.builder.UserBuilder.CURRENT_USER_UUID;
import static io.github.student.agile.builder.UserBuilder.createCurrentLoggedInUser;
import static io.github.student.agile.common.exception.ExceptionMessages.IMPOSSIBLE_ISSUE_STATUS_CHANGE_SPRINT_EMPTY;
import static io.github.student.agile.common.exception.ExceptionMessages.IMPOSSIBLE_ISSUE_STATUS_CHANGE_SPRINT_NOT_ACTIVE;
import static io.github.student.agile.common.exception.ExceptionMessages.ISSUE_DOES_NOT_EXISTS;
import static io.github.student.agile.common.exception.ExceptionMessages.ISSUE_PRIORITY_DOES_NOT_EXISTS;
import static io.github.student.agile.common.exception.ExceptionMessages.ISSUE_TYPE_DOES_NOT_EXISTS;
import static io.github.student.agile.common.exception.ExceptionMessages.NULL_IDENTIFIER;
import static io.github.student.agile.common.exception.ExceptionMessages.PROJECT_DOES_NOT_EXISTS;
import static io.github.student.agile.common.exception.ExceptionMessages.PROJECT_ID_EMPTY;
import static io.github.student.agile.common.exception.ExceptionMessages.SPRINT_DOES_NOT_EXISTS;
import static io.github.student.agile.common.exception.ExceptionMessages.STATUS_DOES_NOT_EXISTS;
import static io.github.student.agile.common.exception.ExceptionMessages.STATUS_FLOW_ORDER_VIOLATION;
import static io.github.student.agile.dictionary.IssueStatusID.CODE_REVIEW;
import static io.github.student.agile.dictionary.IssueStatusID.DONE;
import static io.github.student.agile.dictionary.IssueStatusID.IN_PROGRESS;
import static io.github.student.agile.dictionary.IssueStatusID.IN_TESTS;
import static io.github.student.agile.dictionary.IssueStatusID.TO_DO;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class IssueServiceTest {

    private static final int PROJECT_ID = 3;
    private static final int ISSUE_ID = 11;
    private static final int SPRINT_ID = 7;

    @Mock
    private IssueRepository issueRepository;
    @Mock
    private ProjectRepository projectRepository;
    @Mock
    private IssueStatusRepository issueStatusRepository;
    @Mock
    private IssuePriorityRepository issuePriorityRepository;
    @Mock
    private IssueTypeRepository issueTypeRepository;
    @Mock
    private SprintRepository sprintRepository;
    @Mock
    private BacklogRepository backlogRepository;
    @Mock
    private UserService userService;
    @Mock
    private CommentService commentService;

    private IssueServiceImpl issueService;
    private Project project;

    @BeforeEach
    void setUp() {
        issueService = new IssueServiceImpl(issueRepository, projectRepository, issueStatusRepository, issuePriorityRepository,
                issueTypeRepository, sprintRepository, backlogRepository, userService,
                new IssueDTOMapper(userService, commentService), new IssueGeneralDTOMapper(userService));
        Backlog backlog = new Backlog();
        backlog.setIssues(new HashSet<>());
        project = Project.builder().id(PROJECT_ID).backlog(backlog).build();
    }

    // --- reading issues ---

    @Test
    void getIssuesGeneral_happyPathTest() {
        project.getBacklog().getIssues().addAll(Set.of(issue(1, TO_DO), issue(2, DONE)));
        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.of(project));

        List<IssueGeneralDTO> issues = issueService.getIssuesGeneral(PROJECT_ID);

        assertEquals(2, issues.size());
    }

    @Test
    void getIssuesGeneral_throwsProjectDoesNotExistsExceptionTest() {
        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.empty());

        assertMessage(PROJECT_DOES_NOT_EXISTS, () -> issueService.getIssuesGeneral(PROJECT_ID));
    }

    @Test
    void getProductBacklog_happyPathTest() {
        Issue todoOutsideSprint = issue(1, TO_DO);
        Issue todoInSprint = issue(2, TO_DO);
        todoInSprint.setSprint(sprint(true));
        Issue inProgressOutsideSprint = issue(3, IN_PROGRESS);
        project.getBacklog().getIssues().addAll(Set.of(todoOutsideSprint, todoInSprint, inProgressOutsideSprint));
        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.of(project));

        List<IssueGeneralDTO> backlog = issueService.getProductBacklog(PROJECT_ID);

        assertEquals(1, backlog.size());
        assertEquals(1, backlog.get(0).getId());
    }

    @Test
    void getProductBacklog_throwsProjectDoesNotExistsExceptionTest() {
        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.empty());

        assertMessage(PROJECT_DOES_NOT_EXISTS, () -> issueService.getProductBacklog(PROJECT_ID));
    }

    @Test
    void getBacklogHistory_returnsOnlyDoneIssuesTest() {
        Issue done = issue(1, DONE);
        done.setIssueType(type(TO_DO.getStatusID())); // type id equal to another status id must not matter
        Issue todo = issue(2, TO_DO);
        todo.setIssueType(type(DONE.getStatusID()));
        Issue withoutStatus = issue(3, TO_DO);
        withoutStatus.setIssueStatus(null);
        project.getBacklog().getIssues().addAll(Set.of(done, todo, withoutStatus));
        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.of(project));

        List<IssueGeneralDTO> history = issueService.getBacklogHistory(PROJECT_ID);

        assertEquals(List.of(1), history.stream().map(IssueGeneralDTO::getId).toList());
    }

    @Test
    void getBacklogHistory_throwsProjectDoesNotExistsExceptionTest() {
        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.empty());

        assertMessage(PROJECT_DOES_NOT_EXISTS, () -> issueService.getBacklogHistory(PROJECT_ID));
    }

    @Test
    void getIssueDetails_happyPathTest() {
        Issue issue = issue(ISSUE_ID, TO_DO);
        issue.setProjectID(PROJECT_ID);
        issue.setReporterID(CURRENT_USER_UUID);
        when(issueRepository.findById(ISSUE_ID)).thenReturn(Optional.of(issue));
        when(userService.getUserSafely(CURRENT_USER_UUID)).thenReturn(createCurrentLoggedInUser());

        IssueDTO details = issueService.getIssueDetails(ISSUE_ID);

        assertEquals(ISSUE_ID, details.getIssueID());
        assertEquals(PROJECT_ID, details.getProjectID());
        assertEquals(TO_DO.getStatusID(), details.getIssueStatusID());
        assertEquals(createCurrentLoggedInUser(), details.getReporter());
        assertTrue(details.getComments().isEmpty());
    }

    @Test
    void getIssueDetails_throwsIssueDoesNotExistsExceptionTest() {
        when(issueRepository.findById(ISSUE_ID)).thenReturn(Optional.empty());

        assertMessage(ISSUE_DOES_NOT_EXISTS, () -> issueService.getIssueDetails(ISSUE_ID));
    }

    @Test
    void getGeneralIssuesInfoByUserID_returnsUserIssuesTest() {
        when(userService.getCurrentLoggedUser()).thenReturn(createCurrentLoggedInUser());
        when(issueRepository.findAllByAssigneeID(CURRENT_USER_UUID)).thenReturn(List.of(issue(1, TO_DO), issue(2, TO_DO)));

        assertEquals(2, issueService.getGeneralIssuesInfoByUserID().size());
    }

    @Test
    void getGeneralIssuesInfoByUserID_returnsEmptyListTest() {
        when(userService.getCurrentLoggedUser()).thenReturn(createCurrentLoggedInUser());
        when(issueRepository.findAllByAssigneeID(CURRENT_USER_UUID)).thenReturn(List.of());

        assertTrue(issueService.getGeneralIssuesInfoByUserID().isEmpty());
    }

    @Test
    void getGeneralIssuesInfoBySprintID_happyPathTest() {
        Sprint sprint = sprint(true);
        Issue issue = issue(1, TO_DO);
        issue.setSprint(sprint);
        when(sprintRepository.findById(SPRINT_ID)).thenReturn(Optional.of(sprint));
        when(issueRepository.findAllBySprint(sprint)).thenReturn(List.of(issue));

        List<IssueGeneralDTO> issues = issueService.getGeneralIssuesInfoBySprintID(SPRINT_ID);

        assertEquals(1, issues.size());
        assertEquals(SPRINT_ID, issues.get(0).getSprintID());
    }

    @Test
    void getGeneralIssuesInfoBySprintID_throwsSprintDoesNotExistsExceptionTest() {
        when(sprintRepository.findById(SPRINT_ID)).thenReturn(Optional.empty());

        assertMessage(SPRINT_DOES_NOT_EXISTS, () -> issueService.getGeneralIssuesInfoBySprintID(SPRINT_ID));
    }

    @Test
    void getGeneralIssuesInfoBySprintID_throwsNullIdentifierExceptionTest() {
        assertThrows(NullIdentifierException.class, () -> issueService.getGeneralIssuesInfoBySprintID(null));
    }

    // --- creating and updating ---

    @Test
    void createIssue_happyPathTest() {
        IssueMRO request = createDefaultIssue(PROJECT_ID);
        stubProjectAndToDoStatus();
        when(issueTypeRepository.findById(request.getIssueTypeID())).thenReturn(Optional.of(type(request.getIssueTypeID())));
        when(issuePriorityRepository.findById(request.getIssuePriorityID())).thenReturn(Optional.of(priority(request.getIssuePriorityID())));
        when(userService.getCurrentLoggedUser()).thenReturn(createCurrentLoggedInUser());

        IssueDTO created = issueService.createIssue(request);

        ArgumentCaptor<Issue> saved = ArgumentCaptor.forClass(Issue.class);
        verify(issueRepository).save(saved.capture());
        assertEquals(request.getName(), created.getName());
        assertEquals(request.getEstimation(), created.getEstimation());
        assertEquals(TO_DO.getStatusID(), created.getIssueStatusID());
        assertEquals(request.getIssueTypeID(), created.getIssueTypeID());
        assertEquals(request.getIssuePriorityID(), created.getIssuePriorityID());
        assertEquals(CURRENT_USER_UUID, saved.getValue().getReporterID());
        assertTrue(project.getBacklog().getIssues().contains(saved.getValue()));
        verify(backlogRepository).save(project.getBacklog());
    }

    @Test
    void createIssue_withoutTypeAndPriorityTest() {
        IssueMRO request = createDefaultIssue(PROJECT_ID);
        request.setIssueTypeID(null);
        request.setIssuePriorityID(null);
        stubProjectAndToDoStatus();
        when(userService.getCurrentLoggedUser()).thenReturn(createCurrentLoggedInUser());

        IssueDTO created = issueService.createIssue(request);

        assertNull(created.getIssueTypeID());
        assertNull(created.getIssuePriorityID());
    }

    @Test
    void createIssue_throwsProjectDoesNotExistsExceptionTest() {
        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.empty());

        assertMessage(PROJECT_DOES_NOT_EXISTS, () -> issueService.createIssue(createDefaultIssue(PROJECT_ID)));
    }

    @Test
    void createIssue_throwsIssueTypeDoesNotExistsExceptionTest() {
        IssueMRO request = createIssueWithFakeIssueTypeID(PROJECT_ID);
        stubProjectAndToDoStatus();
        when(issueTypeRepository.findById(request.getIssueTypeID())).thenReturn(Optional.empty());

        assertMessage(ISSUE_TYPE_DOES_NOT_EXISTS, () -> issueService.createIssue(request));
        verify(issueRepository, never()).save(any());
    }

    @Test
    void createIssue_throwsIssuePriorityDoesNotExistsExceptionTest() {
        IssueMRO request = createIssueWithFakeIssuePriorityID(PROJECT_ID);
        stubProjectAndToDoStatus();
        when(issueTypeRepository.findById(request.getIssueTypeID())).thenReturn(Optional.of(type(request.getIssueTypeID())));
        when(issuePriorityRepository.findById(request.getIssuePriorityID())).thenReturn(Optional.empty());

        assertMessage(ISSUE_PRIORITY_DOES_NOT_EXISTS, () -> issueService.createIssue(request));
        verify(issueRepository, never()).save(any());
    }

    @Test
    void createIssue_throwsBusinessRuleException_whenMixingEstimationUnitsInProject() {
        IssueMRO request = createDefaultIssue(PROJECT_ID);
        request.setEstimation(Estimation.of(4, EstimationUnit.HOURS));
        Issue existing = issue(1, TO_DO);
        existing.setEstimation(Estimation.of(3, EstimationUnit.STORY_POINTS));
        stubProjectAndToDoStatus();
        when(issueRepository.findAllByProjectID(PROJECT_ID)).thenReturn(List.of(existing));

        assertThrows(BusinessRuleException.class, () -> issueService.createIssue(request));
        verify(issueRepository, never()).save(any());
    }

    @Test
    void updateIssue_happyPathTest() {
        Issue existing = issue(ISSUE_ID, TO_DO);
        existing.setProjectID(PROJECT_ID);
        IssueMRO request = IssueMRO.builder().issueID(ISSUE_ID).name(OTHER_ISSUE_NAME)
                .description(OTHER_ISSUE_DESCRIPTION).estimation(OTHER_ISSUE_ESTIMATION).build();
        when(issueRepository.findById(ISSUE_ID)).thenReturn(Optional.of(existing));

        IssueDTO updated = issueService.updateIssue(request);

        assertEquals(OTHER_ISSUE_NAME, updated.getName());
        assertEquals(OTHER_ISSUE_DESCRIPTION, updated.getDescription());
        assertEquals(OTHER_ISSUE_ESTIMATION, updated.getEstimation());
        verify(issueRepository).save(existing);
    }

    @Test
    void updateIssue_keepsOwnUnitChangeWhenIssueIsTheOnlyEstimatedOneTest() {
        Issue existing = issue(ISSUE_ID, TO_DO);
        existing.setProjectID(PROJECT_ID);
        existing.setEstimation(Estimation.of(3, EstimationUnit.STORY_POINTS));
        IssueMRO request = IssueMRO.builder().issueID(ISSUE_ID).name("n").description("d")
                .estimation(Estimation.of(5, EstimationUnit.HOURS)).build();
        when(issueRepository.findById(ISSUE_ID)).thenReturn(Optional.of(existing));
        when(issueRepository.findAllByProjectID(PROJECT_ID)).thenReturn(List.of(existing));

        assertEquals(EstimationUnit.HOURS, issueService.updateIssue(request).getEstimation().unit());
    }

    @Test
    void updateIssue_throwsNullIdentifierExceptionTest() {
        IssueMRO request = IssueMRO.builder().name(OTHER_ISSUE_NAME).build();

        assertMessage(NULL_IDENTIFIER, () -> issueService.updateIssue(request));
    }

    @Test
    void updateIssue_throwsIssueDoesNotExistsExceptionTest() {
        when(issueRepository.findById(ISSUE_ID)).thenReturn(Optional.empty());

        assertMessage(ISSUE_DOES_NOT_EXISTS, () -> issueService.updateIssue(IssueMRO.builder().issueID(ISSUE_ID).build()));
    }

    @Test
    void updateIssue_throwsIssuePriorityDoesNotExistsExceptionTest() {
        Issue existing = issue(ISSUE_ID, TO_DO);
        IssueMRO request = IssueMRO.builder().issueID(ISSUE_ID).name("n").description("d").issuePriorityID(-10).build();
        when(issueRepository.findById(ISSUE_ID)).thenReturn(Optional.of(existing));
        when(issuePriorityRepository.findById(-10)).thenReturn(Optional.empty());

        assertMessage(ISSUE_PRIORITY_DOES_NOT_EXISTS, () -> issueService.updateIssue(request));
        verify(issueRepository, never()).save(any());
    }

    @Test
    void updateIssue_throwsBusinessRuleException_whenMixingEstimationUnitsInProject() {
        Issue existing = issue(ISSUE_ID, TO_DO);
        existing.setProjectID(PROJECT_ID);
        Issue other = issue(1, TO_DO);
        other.setEstimation(Estimation.of(3, EstimationUnit.STORY_POINTS));
        IssueMRO request = IssueMRO.builder().issueID(ISSUE_ID).name("n").description("d")
                .estimation(Estimation.of(5, EstimationUnit.HOURS)).build();
        when(issueRepository.findById(ISSUE_ID)).thenReturn(Optional.of(existing));
        when(issueRepository.findAllByProjectID(PROJECT_ID)).thenReturn(List.of(existing, other));

        assertThrows(BusinessRuleException.class, () -> issueService.updateIssue(request));
        verify(issueRepository, never()).save(any());
    }

    // --- deleting and assignment ---

    @Test
    void deleteIssue_happyPathTest() {
        Issue existing = issue(ISSUE_ID, TO_DO);
        existing.setProjectID(PROJECT_ID);
        project.getBacklog().getIssues().add(existing);
        when(issueRepository.findById(ISSUE_ID)).thenReturn(Optional.of(existing));
        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.of(project));

        issueService.deleteIssue(ISSUE_ID);

        assertTrue(project.getBacklog().getIssues().isEmpty());
        verify(backlogRepository).save(project.getBacklog());
        verify(issueRepository).deleteById(ISSUE_ID);
    }

    @Test
    void deleteIssue_throwsProjectIdEmptyExceptionTest() {
        when(issueRepository.findById(ISSUE_ID)).thenReturn(Optional.of(issue(ISSUE_ID, TO_DO)));

        assertMessage(PROJECT_ID_EMPTY, () -> issueService.deleteIssue(ISSUE_ID));
        verify(issueRepository, never()).deleteById(any());
    }

    @Test
    void deleteIssue_throwsIssueDoesNotExistsExceptionTest() {
        when(issueRepository.findById(ISSUE_ID)).thenReturn(Optional.empty());

        assertMessage(ISSUE_DOES_NOT_EXISTS, () -> issueService.deleteIssue(ISSUE_ID));
    }

    @Test
    void assignCurrentUserToIssue_happyPathTest() {
        Issue existing = issue(ISSUE_ID, TO_DO);
        when(issueRepository.findById(ISSUE_ID)).thenReturn(Optional.of(existing));
        when(userService.getCurrentLoggedUser()).thenReturn(createCurrentLoggedInUser());

        issueService.assignCurrentUserToIssue(ISSUE_ID);

        assertEquals(CURRENT_USER_UUID, existing.getAssigneeID());
        verify(issueRepository).save(existing);
    }

    @Test
    void assignCurrentUserToIssue_throwsIssueDoesNotExistsExceptionTest() {
        when(issueRepository.findById(ISSUE_ID)).thenReturn(Optional.empty());

        assertMessage(ISSUE_DOES_NOT_EXISTS, () -> issueService.assignCurrentUserToIssue(ISSUE_ID));
    }

    @Test
    void deleteUserToIssueAssignment_happyPathTest() {
        Issue existing = issue(ISSUE_ID, TO_DO);
        existing.setAssigneeID(CURRENT_USER_UUID);
        when(issueRepository.findById(ISSUE_ID)).thenReturn(Optional.of(existing));

        issueService.deleteUserToIssueAssignment(ISSUE_ID);

        assertNull(existing.getAssigneeID());
        verify(issueRepository).save(existing);
    }

    @Test
    void deleteUserToIssueAssignment_throwsIssueDoesNotExistsExceptionTest() {
        when(issueRepository.findById(ISSUE_ID)).thenReturn(Optional.empty());

        assertMessage(ISSUE_DOES_NOT_EXISTS, () -> issueService.deleteUserToIssueAssignment(ISSUE_ID));
    }

    // --- status flow ---

    @Test
    void changeIssueStatus_happyPathTest() {
        assertStatusChangeAllowed(TO_DO, IN_PROGRESS);
    }

    @Test
    void changeIssueStatus_throwsStatusFlowOrderViolation_happyPath_IssueComesBackFromCodeReviewToInProgress() {
        assertStatusChangeAllowed(CODE_REVIEW, IN_PROGRESS);
    }

    @Test
    void changeIssueStatus_throwsStatusFlowOrderViolation_happyPath_IssueComesBackFromTestsToInProgress() {
        assertStatusChangeAllowed(IN_TESTS, IN_PROGRESS);
    }

    @Test
    void changeIssueStatus_throwsStatusFlowOrderViolation_StatusChangeOfDONEIssue() {
        assertStatusChangeRejected(DONE, IN_PROGRESS);
    }

    @Test
    void changeIssueStatus_throwsStatusFlowOrderViolation_UnnaturalStatusFlowOrder() {
        assertStatusChangeRejected(TO_DO, DONE);
    }

    @Test
    void changeIssueStatus_throwsIssueDoesNotExistsExceptionTest() {
        when(issueRepository.findById(ISSUE_ID)).thenReturn(Optional.empty());

        assertMessage(ISSUE_DOES_NOT_EXISTS, () -> issueService.changeIssueStatus(ISSUE_ID, IN_PROGRESS.getStatusID()));
    }

    @Test
    void changeIssueStatus_throwsNullIdentifierExceptionTest() {
        assertThrows(NullIdentifierException.class, () -> issueService.changeIssueStatus(null, IN_PROGRESS.getStatusID()));
    }

    @Test
    void changeIssueStatus_throwsStatusChangeImpossibleSprintUnassignedExceptionTest() {
        when(issueRepository.findById(ISSUE_ID)).thenReturn(Optional.of(issue(ISSUE_ID, TO_DO)));

        assertMessage(IMPOSSIBLE_ISSUE_STATUS_CHANGE_SPRINT_EMPTY, () -> issueService.changeIssueStatus(ISSUE_ID, IN_PROGRESS.getStatusID()));
    }

    @Test
    void changeIssueStatus_throwsStatusChangeImpossibleSprintNotActiveExceptionTest() {
        Issue existing = issue(ISSUE_ID, TO_DO);
        existing.setSprint(sprint(false));
        when(issueRepository.findById(ISSUE_ID)).thenReturn(Optional.of(existing));

        assertMessage(IMPOSSIBLE_ISSUE_STATUS_CHANGE_SPRINT_NOT_ACTIVE, () -> issueService.changeIssueStatus(ISSUE_ID, IN_PROGRESS.getStatusID()));
    }

    @Test
    void changeIssueStatus_throwsStatusChangeImpossibleGivenStatusDoesNotExistsExceptionTest() {
        Issue existing = issue(ISSUE_ID, TO_DO);
        existing.setSprint(sprint(true));
        when(issueRepository.findById(ISSUE_ID)).thenReturn(Optional.of(existing));
        when(issueStatusRepository.findById(99)).thenReturn(Optional.empty());

        assertMessage(STATUS_DOES_NOT_EXISTS, () -> issueService.changeIssueStatus(ISSUE_ID, 99));
    }

    private void assertStatusChangeAllowed(IssueStatusID from, IssueStatusID to) {
        Issue existing = issueInActiveSprint(from);
        when(issueStatusRepository.findById(to.getStatusID())).thenReturn(Optional.of(status(to)));

        issueService.changeIssueStatus(ISSUE_ID, to.getStatusID());

        assertEquals(to.getStatusID(), existing.getIssueStatus().getId());
        verify(issueRepository).save(existing);
    }

    private void assertStatusChangeRejected(IssueStatusID from, IssueStatusID to) {
        Issue existing = issueInActiveSprint(from);
        when(issueStatusRepository.findById(to.getStatusID())).thenReturn(Optional.of(status(to)));

        assertMessage(STATUS_FLOW_ORDER_VIOLATION, () -> issueService.changeIssueStatus(ISSUE_ID, to.getStatusID()));
        assertEquals(from.getStatusID(), existing.getIssueStatus().getId());
        verify(issueRepository, never()).save(any());
    }

    // --- helpers ---

    private Issue issueInActiveSprint(IssueStatusID statusID) {
        Issue existing = issue(ISSUE_ID, statusID);
        existing.setSprint(sprint(true));
        when(issueRepository.findById(ISSUE_ID)).thenReturn(Optional.of(existing));
        return existing;
    }

    private void stubProjectAndToDoStatus() {
        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.of(project));
        when(issueStatusRepository.findById(TO_DO.getStatusID())).thenReturn(Optional.of(status(TO_DO)));
    }

    private static Issue issue(int id, IssueStatusID statusID) {
        return Issue.builder().id(id).name("Issue " + id).description("d").issueStatus(status(statusID)).comments(new HashSet<>()).build();
    }

    private static IssueStatus status(IssueStatusID statusID) {
        IssueStatus status = new IssueStatus();
        status.setId(statusID.getStatusID());
        return status;
    }

    private static IssueType type(Integer id) {
        IssueType type = new IssueType();
        type.setId(id);
        return type;
    }

    private static IssuePriority priority(Integer id) {
        IssuePriority priority = new IssuePriority();
        priority.setId(id);
        return priority;
    }

    private static Sprint sprint(boolean active) {
        return Sprint.builder().id(SPRINT_ID).name("Sprint").active(active).build();
    }

    private static void assertMessage(String expected, org.junit.jupiter.api.function.Executable call) {
        assertEquals(expected, assertThrows(RuntimeException.class, call).getMessage());
    }
}
