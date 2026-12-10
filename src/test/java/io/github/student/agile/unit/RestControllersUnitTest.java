package io.github.student.agile.unit;

import io.github.student.agile.resource.controller.CommentRestController;
import io.github.student.agile.resource.controller.CommitmentRuleRestController;
import io.github.student.agile.resource.controller.IssueDictionaryRestController;
import io.github.student.agile.resource.controller.IssueRestController;
import io.github.student.agile.resource.controller.SprintRestController;
import io.github.student.agile.resource.domain.IssuePriority;
import io.github.student.agile.resource.domain.IssueStatus;
import io.github.student.agile.resource.domain.IssueType;
import io.github.student.agile.resource.dto.CommentDTO;
import io.github.student.agile.resource.dto.CommitmentRuleDTO;
import io.github.student.agile.resource.dto.IssueDTO;
import io.github.student.agile.resource.dto.IssueGeneralDTO;
import io.github.student.agile.resource.dto.SprintDTO;
import io.github.student.agile.resource.dto.request.CommentMRO;
import io.github.student.agile.resource.dto.request.IssueMRO;
import io.github.student.agile.resource.service.CommentService;
import io.github.student.agile.resource.service.CommitmentRuleService;
import io.github.student.agile.resource.service.IssuePriorityService;
import io.github.student.agile.resource.service.IssueService;
import io.github.student.agile.resource.service.IssueStatusService;
import io.github.student.agile.resource.service.IssueTypeService;
import io.github.student.agile.resource.service.SprintService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RestControllersUnitTest {

    @Mock
    private CommentService commentService;
    @Mock
    private CommitmentRuleService ruleService;
    @Mock
    private IssueService issueService;
    @Mock
    private SprintService sprintService;
    @Mock
    private IssueTypeService issueTypeService;
    @Mock
    private IssueStatusService issueStatusService;
    @Mock
    private IssuePriorityService issuePriorityService;

    @InjectMocks
    private CommentRestController commentController;
    @InjectMocks
    private CommitmentRuleRestController ruleController;
    @InjectMocks
    private IssueRestController issueController;
    @InjectMocks
    private SprintRestController sprintController;
    @InjectMocks
    private IssueDictionaryRestController dictionaryController;

    // ---------- comments ----------

    @Test
    void addCommentDelegatesToService() {
        CommentMRO request = new CommentMRO();
        CommentDTO response = new CommentDTO();
        when(commentService.addCommentToIssue(request)).thenReturn(response);

        ResponseEntity<CommentDTO> result = commentController.addCommentToIssue(request);

        assertEquals(HttpStatus.OK, result.getStatusCode());
        assertSame(response, result.getBody());
    }

    @Test
    void updateCommentDelegatesToService() {
        CommentMRO request = new CommentMRO();
        CommentDTO response = new CommentDTO();
        when(commentService.updateComment(request)).thenReturn(response);

        assertSame(response, commentController.updateComment(request).getBody());
    }

    @Test
    void deleteCommentDelegatesToService() {
        commentController.deleteComment(7);

        verify(commentService).deleteComment(7);
    }

    // ---------- commitment rules ----------

    @Test
    void getAllRulesDelegatesToService() {
        Set<CommitmentRuleDTO> rules = Set.of(new CommitmentRuleDTO());
        when(ruleService.getAllRules(1)).thenReturn(rules);

        assertSame(rules, ruleController.getAllProjectsDODRules(1).getBody());
    }

    @Test
    void defineRuleDelegatesToService() {
        CommitmentRuleDTO dto = new CommitmentRuleDTO();
        when(ruleService.defineRule(1, "rule")).thenReturn(dto);

        assertSame(dto, ruleController.defineSingleRule(1, "rule").getBody());
    }

    @Test
    void updateRuleDelegatesToService() {
        CommitmentRuleDTO dto = new CommitmentRuleDTO();
        when(ruleService.updateRule(2, "rule")).thenReturn(dto);

        assertSame(dto, ruleController.updateSingleRule(2, "rule").getBody());
    }

    @Test
    void deleteRulesDelegateToService() {
        ruleController.deleteSingleRules(1, 2);
        ruleController.deleteAllProjectDefinedRules(1);

        verify(ruleService).deleteRule(1, 2);
        verify(ruleService).deleteAllRules(1);
    }

    // ---------- issues ----------

    @Test
    void issueListEndpointsDelegateToService() {
        List<IssueGeneralDTO> list = List.of(new IssueGeneralDTO());
        when(issueService.getIssuesGeneral(1)).thenReturn(list);
        when(issueService.getProductBacklog(1)).thenReturn(list);
        when(issueService.getBacklogHistory(1)).thenReturn(list);
        when(issueService.getGeneralIssuesInfoByUserID()).thenReturn(list);
        when(issueService.getGeneralIssuesInfoBySprintID(3)).thenReturn(list);

        assertSame(list, issueController.getGeneralIssuesInfoByProjectID(1).getBody());
        assertSame(list, issueController.getProductBacklogByProjectID(1).getBody());
        assertSame(list, issueController.getProductBacklogHistoryByProjectID(1).getBody());
        assertSame(list, issueController.getGeneralIssuesInfoByUserID().getBody());
        assertSame(list, issueController.getGeneralIssuesInfoBySprintID(3).getBody());
    }

    @Test
    void getIssueDetailsDelegatesToService() {
        IssueDTO dto = new IssueDTO();
        when(issueService.getIssueDetails(5)).thenReturn(dto);

        assertSame(dto, issueController.getIssueDetailsByID(5).getBody());
    }

    @Test
    void createIssueReturnsCreatedStatus() {
        IssueMRO request = new IssueMRO();
        IssueDTO dto = new IssueDTO();
        when(issueService.createIssue(request)).thenReturn(dto);

        ResponseEntity<IssueDTO> result = issueController.createIssue(request);

        assertEquals(HttpStatus.CREATED, result.getStatusCode());
        assertSame(dto, result.getBody());
    }

    @Test
    void updateIssueDelegatesToService() {
        IssueMRO request = new IssueMRO();
        IssueDTO dto = new IssueDTO();
        when(issueService.updateIssue(request)).thenReturn(dto);

        assertSame(dto, issueController.updateIssue(request).getBody());
    }

    @Test
    void issueCommandEndpointsDelegateToService() {
        issueController.deleteIssue(1);
        issueController.assignCurrentUserToIssue(2);
        issueController.deleteUserToIssueAssignment(3);
        issueController.changeIssueStatus(4, 5);

        verify(issueService).deleteIssue(1);
        verify(issueService).assignCurrentUserToIssue(2);
        verify(issueService).deleteUserToIssueAssignment(3);
        verify(issueService).changeIssueStatus(4, 5);
    }

    // ---------- sprints ----------

    @Test
    void getActiveSprintDelegatesToService() {
        SprintDTO dto = new SprintDTO();
        when(sprintService.getActiveSprint(1)).thenReturn(dto);

        assertSame(dto, sprintController.getActiveSprint(1).getBody());
    }

    @Test
    void getAllNonActivatedSprintsDelegatesToService() {
        List<SprintDTO> list = List.of(new SprintDTO());
        when(sprintService.getAllNonActivatedSprints(1)).thenReturn(list);

        assertSame(list, sprintController.getAllSprints(1).getBody());
    }

    @Test
    void createSprintReturnsCreatedStatus() {
        SprintDTO request = new SprintDTO();
        SprintDTO created = new SprintDTO();
        when(sprintService.createSprint(request)).thenReturn(created);

        ResponseEntity<SprintDTO> result = sprintController.createSprint(request);

        assertEquals(HttpStatus.CREATED, result.getStatusCode());
        assertSame(created, result.getBody());
    }

    @Test
    void updateSprintDelegatesToService() {
        SprintDTO request = new SprintDTO();
        SprintDTO updated = new SprintDTO();
        when(sprintService.updateSprint(request)).thenReturn(updated);

        assertSame(updated, sprintController.updateSprint(request).getBody());
    }

    @Test
    void sprintCommandEndpointsDelegateToService() {
        sprintController.addIssueToSprint(1, 2);
        sprintController.deleteIssueFromSprint(1, 2);
        sprintController.deleteSprint(3);
        sprintController.startSprint(4);
        sprintController.stopSprint(5);

        verify(sprintService).addIssueToSprint(2, 1);
        verify(sprintService).deleteIssueFromSprint(1, 2);
        verify(sprintService).deleteSprint(3);
        verify(sprintService).startSprint(4);
        verify(sprintService).stopSprint(5);
    }

    // ---------- dictionaries ----------

    @Test
    void dictionaryEndpointsDelegateToServices() {
        List<IssueType> types = List.of(new IssueType());
        List<IssueStatus> statuses = List.of(new IssueStatus());
        List<IssuePriority> priorities = List.of(new IssuePriority());
        when(issueTypeService.getAllIssueTypes()).thenReturn(types);
        when(issueStatusService.getAllIssueStatuses()).thenReturn(statuses);
        when(issuePriorityService.getAllIssuePriorities()).thenReturn(priorities);

        assertSame(types, dictionaryController.getAllIssueTypes());
        assertSame(statuses, dictionaryController.getAllIssueStatuses());
        assertSame(priorities, dictionaryController.getAllIssuePriorities());
    }
}