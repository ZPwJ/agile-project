package io.github.student.agile.service;

import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.IssueStatus;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.domain.dictionary.IssueStatusID;
import io.github.student.agile.resource.repository.IssueRepository;
import io.github.student.agile.resource.repository.SprintRepository;
import io.github.student.agile.resource.service.VelocityService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verifyNoInteractions;


class VelocityServiceTest {

    private SprintRepository sprintRepository;
    private IssueRepository issueRepository;
    private VelocityService velocityService;
    private Sprint sprint;

    @BeforeEach
    void setUp() {
        sprintRepository = mock(SprintRepository.class);
        issueRepository = mock(IssueRepository.class);
        velocityService = new VelocityService(
                sprintRepository, issueRepository);

        sprint = Sprint.builder().id(1).build();

        when(sprintRepository.findById(1))
                .thenReturn(Optional.of(sprint));
    }

    private Issue createIssue(Integer estimation, IssueStatusID status) {
        IssueStatus issueStatus = new IssueStatus();
        issueStatus.setId(status.getStatusID());

        return Issue.builder()
                .estimation(estimation)
                .issueStatus(issueStatus)
                .sprint(sprint)
                .build();
    }

    @Test
    void calculateVelocity_completedIssues() {
        when(issueRepository.findAllBySprint(sprint))
                .thenReturn(List.of(
                        createIssue(5, IssueStatusID.DONE),
                        createIssue(3, IssueStatusID.DONE)
                ));

        assertEquals(8, velocityService.calculateVelocity(1));
    }

    @Test
    void calculateVelocity_mixedIssues() {
        when(issueRepository.findAllBySprint(sprint))
                .thenReturn(List.of(
                        createIssue(5, IssueStatusID.DONE),
                        createIssue(8, IssueStatusID.IN_PROGRESS),
                        createIssue(3, IssueStatusID.DONE),
                        createIssue(4, IssueStatusID.TO_DO)
                ));

        assertEquals(8, velocityService.calculateVelocity(1));
    }

    @Test
    void calculateVelocity_uncompletedIssues() {
        when(issueRepository.findAllBySprint(sprint))
                .thenReturn(List.of(
                        createIssue(5, IssueStatusID.TO_DO),
                        createIssue(8, IssueStatusID.IN_PROGRESS)
                ));

        assertEquals(0, velocityService.calculateVelocity(1));
    }

    @Test
    void calculateVelocity_missingEstimation() {
        when(issueRepository.findAllBySprint(sprint))
                .thenReturn(List.of(
                        createIssue(null, IssueStatusID.DONE),
                        createIssue(5, IssueStatusID.DONE)
                ));

        assertEquals(5, velocityService.calculateVelocity(1));
    }

    @Test
    void calculateVelocity_emptySprint() {
        when(issueRepository.findAllBySprint(sprint))
                .thenReturn(List.of());

        assertEquals(0, velocityService.calculateVelocity(1));
    }

    @Test
    void calculateVelocity_missingStatus() {
        Issue issue = Issue.builder()
                .estimation(5)
                .sprint(sprint)
                .build();

        when(issueRepository.findAllBySprint(sprint))
                .thenReturn(List.of(issue));

        assertEquals(0, velocityService.calculateVelocity(1));
    }

    @Test
    void calculateVelocity_sprintDoesNotExist() {
        when(sprintRepository.findById(999))
                .thenReturn(Optional.empty());

        assertThrows(RuntimeException.class,
                () -> velocityService.calculateVelocity(999));

        verifyNoInteractions(issueRepository);
    }
}
