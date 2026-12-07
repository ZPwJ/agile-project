
package io.github.student.agile.service;

import io.github.student.agile.config.TestConfiguration;

import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.IssueStatus;
import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.domain.Sprint;

import io.github.student.agile.resource.dto.SprintRaportDTO;

import io.github.student.agile.resource.repository.IssueRepository;
import io.github.student.agile.resource.repository.IssueStatusRepository;
import io.github.student.agile.resource.repository.ProjectRepository;
import io.github.student.agile.resource.repository.SprintRepository;

import io.github.student.agile.resource.service.RaportSprintService;
import io.github.student.agile.resource.service.SprintService;
import io.github.student.agile.resource.service.UserService;

import jakarta.transaction.Transactional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.mockito.Mockito;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.ZonedDateTime;
import java.time.LocalDate;
import java.util.List;

import static io.github.student.agile.builder.ProjectBuilder.createProjectEntity;
import static io.github.student.agile.builder.SprintBuilder.createSprintEntity;
import static io.github.student.agile.builder.IssueBuilder.createIssueEntityWithSprint;
import static io.github.student.agile.builder.UserBuilder.createCurrentLoggedInUser;

import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.DONE;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.IN_PROGRESS;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(classes = TestConfiguration.class)
@Transactional
public class RaportSprintServiceTest {

    @Autowired
    private RaportSprintService raportSprintService;

    @Autowired
    private SprintService sprintService;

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
        Mockito.when(userService.getCurrentLoggedUser())
                .thenReturn(createCurrentLoggedInUser());

        defaultScrumProject =
                projectRepository.save(createProjectEntity());
    }


    @Test
    public void shouldReturnCorrectSprintReport() {
        // given
        Sprint sprint = createTestSprint();
        sprint.setEndDate(sprint.getStartDate().plusDays(14));
        sprintRepository.save(sprint);

        createTestIssue(sprint, DONE.getStatusID(), 5);
        createTestIssue(sprint, DONE.getStatusID(), 8);
        createTestIssue(sprint, IN_PROGRESS.getStatusID(), 3);

        // when
        SprintRaportDTO raport =
                raportSprintService.getRaport(sprint.getId());

        // then
        assertNotNull(raport);

        assertEquals(sprint.getId(), raport.getSprintId());
        assertEquals(sprint.getName(), raport.getSprintName());
        assertEquals(defaultScrumProject.getId(), raport.getProjectId());
        assertEquals(sprint.getStartDate(), raport.getStartTime());
        assertEquals(sprint.getEndDate(), raport.getEndTime());

        assertEquals(3, raport.getCountIssues());
        assertEquals(2, raport.getCountIssuesDone());
        assertEquals(1, raport.getCountIssuesNotDone());

        assertEquals(13, raport.getSumVelocityDone());
        assertEquals(3, raport.getSumVelocityNotDone());
    }


    @Test
    public void shouldThrowExceptionForNonExistingSprint() {
        // given
        Integer sprintId = -10;

        // when
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> raportSprintService.getRaport(sprintId)
        );

        // then
        assertEquals(
                HttpStatus.NOT_FOUND,
                exception.getStatusCode()
        );
    }


    @Test
    public void shouldReturnZerosForEmptySprint() {
        // given
        Sprint sprint = createTestSprint();

        // when
        SprintRaportDTO raport =
                raportSprintService.getRaport(sprint.getId());

        // then
        assertEquals(0, raport.getCountIssues());
        assertNull(raport.getInitialIssueCount());
        assertEquals(0, raport.getCountIssuesDone());
        assertEquals(0, raport.getCountIssuesNotDone());

        assertEquals(0, raport.getSumVelocityDone());
        assertEquals(0, raport.getSumVelocityNotDone());
    }


    @Test
    public void shouldCountCompletedAndIncompleteIssues() {
        // given
        Sprint sprint = createTestSprint();

        createTestIssue(sprint, DONE.getStatusID(), 5);
        createTestIssue(sprint, DONE.getStatusID(), 3);
        createTestIssue(sprint, IN_PROGRESS.getStatusID(), 8);

        // when
        SprintRaportDTO raport =
                raportSprintService.getRaport(sprint.getId());

        // then
        assertEquals(3, raport.getCountIssues());
        assertEquals(2, raport.getCountIssuesDone());
        assertEquals(1, raport.getCountIssuesNotDone());
    }


    @Test
    public void shouldReturnCorrectVelocity() {
        // given
        Sprint sprint = createTestSprint();

        createTestIssue(sprint, DONE.getStatusID(), 5);
        createTestIssue(sprint, DONE.getStatusID(), 8);
        createTestIssue(sprint, IN_PROGRESS.getStatusID(), 10);

        // when
        Integer velocity =
                issueRepository.sumVelocityIssuesDoneBySprint_Id(
                        sprint.getId()
                );

        // then
        assertEquals(13, velocity);
    }


    @Test
    public void shouldHandleMissingEstimation() {
        // given
        Sprint sprint = createTestSprint();

        createTestIssue(sprint, DONE.getStatusID(), null);
        createTestIssue(sprint, DONE.getStatusID(), 5);

        // when
        SprintRaportDTO raport =
                raportSprintService.getRaport(sprint.getId());

        // then
        assertEquals(2, raport.getCountIssues());
        assertEquals(2, raport.getCountIssuesDone());
        assertEquals(5, raport.getSumVelocityDone());
    }

    @Test
    public void shouldPreserveInitialCountWhenScopeChanges() {
        Sprint sprint = createTestSprint();
        Issue first = createTestIssue(sprint, DONE.getStatusID(), 5);
        sprint.getSprintIssues().add(first);
        sprintService.startSprint(sprint.getId());

        Issue later = createIssueEntityWithSprint(null);
        later = issueRepository.save(later);
        sprintService.addIssueToSprint(later.getId(), sprint.getId());
        sprintService.deleteIssueFromSprint(sprint.getId(), first.getId());
        sprintRepository.flush();

        SprintRaportDTO raport = raportSprintService.getRaport(sprint.getId());
        assertEquals(1, raport.getInitialIssueCount());
        assertEquals(1, raport.getCountIssues());
        assertEquals(0, raport.getCountIssuesDone());
    }

    @Test
    public void shouldIncludeEstimationForIssueWithoutStatus() {
        Sprint sprint = createTestSprint();
        Issue issue = createIssueEntityWithSprint(sprint);
        issue.setIssueStatus(null);
        issue.setEstimation(7);
        issueRepository.save(issue);

        SprintRaportDTO raport = raportSprintService.getRaport(sprint.getId());

        assertEquals(1, raport.getCountIssuesNotDone());
        assertEquals(7, raport.getSumVelocityNotDone());
    }

    @Test
    public void shouldCalculateVelocityOnlyForSelectedSprint() {
        // given
        Sprint sprint1 = createTestSprint();
        Sprint sprint2 = createTestSprint();

        createTestIssue(sprint1, DONE.getStatusID(), 5);
        createTestIssue(sprint2, DONE.getStatusID(), 13);

        // when
        SprintRaportDTO raport =
                raportSprintService.getRaport(sprint1.getId());

        // then
        assertEquals(sprint1.getId(), raport.getSprintId());
        assertEquals(1, raport.getCountIssues());
        assertEquals(5, raport.getSumVelocityDone());
    }

    @Test
    public void shouldReturnAllProjectSprintsInStableDateOrder() {
        Sprint laterSprint = createTestSprint();
        laterSprint.setStartDate(ZonedDateTime.parse("2025-02-01T10:00:00Z"));
        sprintRepository.save(laterSprint);

        Sprint earlierSprint = createTestSprint();
        earlierSprint.setStartDate(ZonedDateTime.parse("2025-01-01T10:00:00Z"));
        sprintRepository.save(earlierSprint);

        Sprint undatedSprint = createTestSprint();
        undatedSprint.setStartDate(null);
        sprintRepository.save(undatedSprint);

        Project anotherProject = createProjectEntity();
        anotherProject.setName("Another project");
        anotherProject = projectRepository.save(anotherProject);
        Sprint unrelatedSprint = sprintRepository.save(
                createSprintEntity(anotherProject, Boolean.FALSE)
        );
        createTestIssue(unrelatedSprint, DONE.getStatusID(), 21);
        createTestIssue(earlierSprint, DONE.getStatusID(), 5);
        createTestIssue(earlierSprint, IN_PROGRESS.getStatusID(), 3);

        List<SprintRaportDTO> reports =
                raportSprintService.getProjectRaport(defaultScrumProject.getId(), null, null);

        assertEquals(
                List.of(earlierSprint.getId(), laterSprint.getId(), undatedSprint.getId()),
                reports.stream().map(SprintRaportDTO::getSprintId).toList()
        );
        SprintRaportDTO earlierReport = reports.getFirst();
        assertEquals(1, earlierReport.getCountIssuesDone());
        assertEquals(1, earlierReport.getCountIssuesNotDone());
        assertEquals(5, earlierReport.getSumVelocityDone());
        assertEquals(0, reports.get(1).getCountIssuesDone());
        assertEquals(0, reports.get(1).getCountIssuesNotDone());
        assertEquals(0, reports.get(1).getSumVelocityDone());
    }

    @Test
    public void shouldFilterProjectSprintReportsByInclusiveStartDateRange() {
        Sprint startsBeforeRangeButOverlaps = createTestSprint();
        startsBeforeRangeButOverlaps.setStartDate(ZonedDateTime.parse("2024-12-31T23:00:00Z"));
        startsBeforeRangeButOverlaps.setEndDate(ZonedDateTime.parse("2025-01-02T00:00:00Z"));
        sprintRepository.save(startsBeforeRangeButOverlaps);

        Sprint startsOnFirstDay = createTestSprint();
        startsOnFirstDay.setStartDate(ZonedDateTime.parse("2025-01-01T00:00:00Z"));
        sprintRepository.save(startsOnFirstDay);

        Sprint startsOnLastDay = createTestSprint();
        startsOnLastDay.setStartDate(ZonedDateTime.parse("2025-01-31T23:59:59Z"));
        sprintRepository.save(startsOnLastDay);

        Sprint startsAfterRange = createTestSprint();
        startsAfterRange.setStartDate(ZonedDateTime.parse("2025-02-01T00:00:00Z"));
        sprintRepository.save(startsAfterRange);

        Sprint undated = createTestSprint();
        undated.setStartDate(null);
        sprintRepository.save(undated);

        Project anotherProject = projectRepository.save(createProjectEntity());
        Sprint otherProjectSprint = createSprintEntity(anotherProject, Boolean.FALSE);
        otherProjectSprint.setStartDate(ZonedDateTime.parse("2025-01-15T00:00:00Z"));
        otherProjectSprint = sprintRepository.save(otherProjectSprint);
        Integer otherProjectSprintId = otherProjectSprint.getId();

        List<SprintRaportDTO> reports = raportSprintService.getProjectRaport(
                defaultScrumProject.getId(),
                LocalDate.parse("2025-01-01"),
                LocalDate.parse("2025-01-31")
        );

        assertEquals(
                List.of(startsOnFirstDay.getId(), startsOnLastDay.getId()),
                reports.stream().map(SprintRaportDTO::getSprintId).toList()
        );
        assertFalse(reports.stream().anyMatch(report -> report.getSprintId().equals(otherProjectSprintId)));
    }

    @Test
    public void shouldFilterProjectSprintReportsWhenOnlyOneDateBoundIsProvided() {
        Sprint earlier = createTestSprint();
        earlier.setStartDate(ZonedDateTime.parse("2025-01-01T00:00:00Z"));
        sprintRepository.save(earlier);

        Sprint later = createTestSprint();
        later.setStartDate(ZonedDateTime.parse("2025-02-01T00:00:00Z"));
        sprintRepository.save(later);

        List<SprintRaportDTO> fromDateReports = raportSprintService.getProjectRaport(
                defaultScrumProject.getId(),
                LocalDate.parse("2025-02-01"),
                null
        );
        List<SprintRaportDTO> toDateReports = raportSprintService.getProjectRaport(
                defaultScrumProject.getId(),
                null,
                LocalDate.parse("2025-01-31")
        );

        assertEquals(List.of(later.getId()), fromDateReports.stream().map(SprintRaportDTO::getSprintId).toList());
        assertEquals(List.of(earlier.getId()), toDateReports.stream().map(SprintRaportDTO::getSprintId).toList());
    }

    @Test
    public void shouldRejectInvalidSprintReportDateRange() {
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> raportSprintService.getProjectRaport(
                        defaultScrumProject.getId(),
                        LocalDate.parse("2025-02-01"),
                        LocalDate.parse("2025-01-31")
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        assertEquals("startDateFrom must be on or before startDateTo", exception.getReason());
    }


    @Test
    public void shouldRejectNonPositiveProjectIdForSprintReport() {
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> raportSprintService.getProjectRaport(-10, null, null)
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
    }

    @Test
    public void shouldReturnNotFoundForUnknownProjectSprintReport() {
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> raportSprintService.getProjectRaport(Integer.MAX_VALUE, null, null)
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
    }


    private Sprint createTestSprint() {
        return sprintRepository.save(
                createSprintEntity(defaultScrumProject, Boolean.FALSE)
        );
    }

    private Issue createTestIssue(
            Sprint sprint,
            Integer statusId,
            Integer estimation
    ) {
        IssueStatus status =
                issueStatusRepository.getReferenceById(statusId);

        Issue issue = createIssueEntityWithSprint(sprint);

        issue.setIssueStatus(status);
        issue.setEstimation(estimation);

        return issueRepository.saveAndFlush(issue);
    }
}
