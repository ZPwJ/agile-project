package io.github.student.agile.service;

import io.github.student.agile.config.TestConfiguration;
import io.github.student.agile.exception.definition.NotFoundException;
import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.IssueStatus;
import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.domain.dictionary.IssueStatusID;
import io.github.student.agile.resource.dto.SingleSprintReportDTO;
import io.github.student.agile.resource.repository.IssueRepository;
import io.github.student.agile.resource.repository.IssueStatusRepository;
import io.github.student.agile.resource.repository.ProjectRepository;
import io.github.student.agile.resource.repository.SprintRepository;
import io.github.student.agile.resource.service.SingleReportService;
import io.github.student.agile.resource.service.SprintHistoryService;
import jakarta.transaction.Transactional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.ZonedDateTime;

import static io.github.student.agile.exception.dictionary.ExceptionMessages.SPRINT_DOES_NOT_EXISTS;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.SPRINT_NOT_STARTED;
import static io.github.student.agile.resource.domain.dictionary.ReportStatus.ACTIVE_MSG;
import static io.github.student.agile.resource.domain.dictionary.ReportStatus.DONE_MSG;
import static io.github.student.agile.builder.IssueBuilder.createIssueEntityWithIssueStatus;
import static io.github.student.agile.builder.ProjectBuilder.createProjectEntity;
import static io.github.student.agile.builder.SprintBuilder.createSprintEntity;
import static java.util.Objects.isNull;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

@SpringBootTest(classes = TestConfiguration.class)
@Transactional
public class ReportServiceTest {
    @Autowired private SingleReportService reportService;

    @Autowired private SprintRepository sprintRepo;
    @Autowired private IssueRepository issueRepo;
    @Autowired private IssueStatusRepository statusRepo;
    @Autowired private ProjectRepository projectRepo;
    @Autowired private SprintHistoryService historyHelper;
    private Project defaultProject;

    @BeforeEach
    public void setUp(){
        defaultProject = createProjectEntity();
        projectRepo.save(defaultProject);
    }

    @Test void generateReport_happyPath_activeTest(){
        //given
        ZonedDateTime sprintStart = ZonedDateTime.now().minusDays(3);
        Sprint sprint = createActiveSprint(sprintStart);
        createUnfinishedIssue(sprint,2,sprintStart,null);
        createUnfinishedIssue(sprint,1,sprintStart.plusDays(1),null);
        createDoneIssue(sprint, 4, sprintStart, sprintStart.plusDays(1));
        //when
        SingleSprintReportDTO report = reportService.generateReport(sprint.getId());
        //then
        assertEquals(sprint.getId(),report.getSprintId());
        assertEquals(sprint.getName(),report.getName());
        assertEquals(defaultProject.getId(),report.getProjectId());
        assertEquals(ACTIVE_MSG, report.getSprintStatusDesc());
        assertEquals(sprintStart,report.getStartTime());
        assertNull(report.getEndTime());
        assertEquals(2, report.getIssuesAtStart());
        assertEquals(3,report.getCurrentIssues());
        assertEquals(1,report.getFinishedIssues());
        assertEquals(2,report.getUnfinishedIssues());
        assertEquals(4,report.getVelocity());
        assertEquals(3,report.getUnfinishedEstimation());
    }
    @Test void generateReport_happyPath_doneTest(){
        //given
        ZonedDateTime sprintStart = ZonedDateTime.now().minusDays(7);
        ZonedDateTime sprintEnd = ZonedDateTime.now().minusDays(1);
        Sprint sprint = createDoneSprint(sprintStart, sprintEnd);
        createUnfinishedIssue(sprint,2,sprintStart,sprintEnd);
        createUnfinishedIssue(sprint,1,sprintStart.plusDays(1),sprintEnd);
        createDoneIssue(sprint, 4, sprintStart, sprintStart.plusDays(1));
        //when
        SingleSprintReportDTO report = reportService.generateReport(sprint.getId());
        //then
        assertEquals(sprint.getId(),report.getSprintId());
        assertEquals(sprint.getName(),report.getName());
        assertEquals(defaultProject.getId(),report.getProjectId());
        assertEquals(DONE_MSG, report.getSprintStatusDesc());
        assertEquals(sprintStart,report.getStartTime());
        assertEquals(sprintEnd,report.getEndTime());
        assertEquals(2, report.getIssuesAtStart());
        assertEquals(3,report.getCurrentIssues());
        assertEquals(1,report.getFinishedIssues());
        assertEquals(2,report.getUnfinishedIssues());
        assertEquals(4,report.getVelocity());
        assertEquals(3,report.getUnfinishedEstimation());
    }
    @Test void generateReport_throwsSprintNotStartedExceptionTest(){
        //given
        Sprint sprint = createSprintEntity(defaultProject, Boolean.FALSE);
        sprintRepo.save(sprint);
        //when-then
        Exception exception = assertThrows(RuntimeException.class, ()->reportService.generateReport(sprint.getId()));
        assertEquals(SPRINT_NOT_STARTED,exception.getMessage());
    }
    @Test void generateReport_throwsSprintDoesNotExistExceptionTest(){
        //given
        Sprint sprint = createSprintEntity(defaultProject, Boolean.FALSE);
        sprintRepo.save(sprint);
        Integer nonexistentId = sprint.getId()+1;
        //when-then
        Exception exception = assertThrows(NotFoundException.class, ()->reportService.generateReport(nonexistentId));
        assertEquals(SPRINT_DOES_NOT_EXISTS,exception.getMessage());
    }
    @Test void generateReport_returnsZerosWhenEmptyTest(){
        //given
        ZonedDateTime sprintStart = ZonedDateTime.now().minusDays(1);
        Sprint sprint = createActiveSprint(sprintStart);
        //when
        SingleSprintReportDTO report = reportService.generateReport(sprint.getId());
        //then
        assertEquals(0, report.getIssuesAtStart());
        assertEquals(0,report.getCurrentIssues());
        assertEquals(0,report.getFinishedIssues());
        assertEquals(0,report.getUnfinishedIssues());
        assertEquals(0,report.getVelocity());
        assertEquals(0,report.getUnfinishedEstimation());
    }
    @Test void generateReport_nullEstimationOnDoneIssueCountsAsZero(){
        //given
        ZonedDateTime sprintStart = ZonedDateTime.now().minusDays(7);
        ZonedDateTime sprintEnd = ZonedDateTime.now().minusDays(1);
        Sprint sprint = createDoneSprint(sprintStart, sprintEnd);
        createUnfinishedIssue(sprint,2,sprintStart,sprintEnd);
        createDoneIssue(sprint, null, sprintStart, sprintStart.plusDays(1));
        createDoneIssue(sprint, 1, sprintStart, sprintStart.plusDays(1));
        //when
        SingleSprintReportDTO report = reportService.generateReport(sprint.getId());
        //then
        assertEquals(3, report.getIssuesAtStart());
        assertEquals(3,report.getCurrentIssues());
        assertEquals(2,report.getFinishedIssues());
        assertEquals(1,report.getUnfinishedIssues());
        assertEquals(1,report.getVelocity());
        assertEquals(2,report.getUnfinishedEstimation());
    }
    @Test void generateReport_nullEstimationOnUnfinishedIssueCountsAsZero(){
        //given
        ZonedDateTime sprintStart = ZonedDateTime.now().minusDays(7);
        ZonedDateTime sprintEnd = ZonedDateTime.now().minusDays(1);
        Sprint sprint = createDoneSprint(sprintStart, sprintEnd);
        createUnfinishedIssue(sprint,null,sprintStart,sprintEnd);
        createDoneIssue(sprint, 2, sprintStart, sprintStart.plusDays(1));
        //when
        SingleSprintReportDTO report = reportService.generateReport(sprint.getId());
        //then
        assertEquals(2, report.getIssuesAtStart());
        assertEquals(2,report.getCurrentIssues());
        assertEquals(1,report.getFinishedIssues());
        assertEquals(1,report.getUnfinishedIssues());
        assertEquals(2,report.getVelocity());
        assertEquals(0,report.getUnfinishedEstimation());
    }
    @Test void generateReport_issuesCompletedInLaterSprintAreNotDone(){
        //given
        ZonedDateTime sprintStart = ZonedDateTime.now().minusDays(7);
        ZonedDateTime sprintEnd = ZonedDateTime.now().minusDays(1);

        Sprint sprint = createDoneSprint(sprintStart, sprintEnd);
        createUnfinishedIssue(sprint,1,sprintStart,sprintEnd);
        createDoneIssue(sprint, 4, sprintStart, sprintStart.plusDays(1));
        Issue doneLater = createDoneIssue(sprint, 2, sprintStart, sprintEnd.plusDays(1));

        Sprint sprint2 = createActiveSprint(sprintEnd);
        historyHelper.addIssueToSprint(doneLater,sprint2,sprintEnd);
        //when
        SingleSprintReportDTO report = reportService.generateReport(sprint.getId());
        //then
        assertEquals(3, report.getIssuesAtStart());
        assertEquals(3,report.getCurrentIssues());
        assertEquals(1,report.getFinishedIssues());
        assertEquals(2,report.getUnfinishedIssues());
        assertEquals(4,report.getVelocity());
        assertEquals(3,report.getUnfinishedEstimation());
    }

    private Sprint createActiveSprint(ZonedDateTime start) {
        Sprint sprint = createSprintEntity(defaultProject, Boolean.TRUE);
        sprint.setStartDate(start);
        return sprintRepo.save(sprint);
    }
    private Sprint createDoneSprint(ZonedDateTime start, ZonedDateTime end) {
        Sprint sprint = createSprintEntity(defaultProject, Boolean.FALSE);
        sprint.setIsDone(Boolean.TRUE);
        sprint.setStartDate(start);
        sprint.setEndDate(end);
        return sprintRepo.save(sprint);
    }
    private Issue createUnfinishedIssue(Sprint sprint, Integer estimation, ZonedDateTime addedAt, ZonedDateTime removedAt){
        Issue issue = createIssueHelper(sprint, IssueStatusID.TO_DO, estimation, addedAt);
        if(!isNull(removedAt)) {
            historyHelper.removeIssueFromSprint(issue, removedAt);
        }
        return issueRepo.save(issue);
    }
    private Issue createDoneIssue(Sprint sprint, Integer estimation, ZonedDateTime addedAt, ZonedDateTime doneAt){
        Issue issue = createIssueHelper(sprint, IssueStatusID.DONE, estimation, addedAt);
        issue.setDoneDate(doneAt);
        return issueRepo.save(issue);
    }
    private Issue createIssueHelper(Sprint sprint, IssueStatusID statusId, Integer estimation, ZonedDateTime addedAt){
        IssueStatus status = statusRepo.findById(statusId.getStatusID()).orElse(null);
        Issue issue = createIssueEntityWithIssueStatus(status);
        issue.setEstimation(estimation);
        issueRepo.save(issue);
        historyHelper.addIssueToSprint(issue,sprint,addedAt);
        return issue;
    }
}
