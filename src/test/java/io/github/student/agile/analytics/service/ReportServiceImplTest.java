
package io.github.student.agile.analytics.service;

import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.IssueStatus;
import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.domain.SprintBacklogHistory;
import io.github.student.agile.resource.domain.dictionary.IssueStatusID;
import io.github.student.agile.analytics.dto.SprintReportDTO;
import io.github.student.agile.resource.dto.UserDTO;
import io.github.student.agile.resource.repository.ProjectRepository;
import io.github.student.agile.resource.repository.SprintHistoryRepository;
import io.github.student.agile.resource.repository.SprintRepository;
import io.github.student.agile.resource.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.anyInt;
import static org.mockito.Mockito.any;

class ReportServiceImplTest {

    private ProjectRepository projectRepository;
    private SprintRepository sprintRepository;
    private SprintHistoryRepository sprintHistoryRepository;
    private UserService userService;

    private ReportServiceImpl reportService;

    private Project project;

    private static final String USER_UUID =
            "be65431c-5951-11ee-8c99-0242ac120002";

    @BeforeEach
    void setUp() {
        projectRepository = mock(ProjectRepository.class);
        sprintRepository = mock(SprintRepository.class);
        sprintHistoryRepository = mock(SprintHistoryRepository.class);
        userService = mock(UserService.class);

        reportService = new ReportServiceImpl(
                projectRepository,
                sprintRepository,
                sprintHistoryRepository,
                userService
        );

        project = Project.builder()
                .id(1)
                .name("Test project")
                .userIDs(Set.of(USER_UUID))
                .build();

        UserDTO currentUser = UserDTO.builder()
                .uuid(USER_UUID)
                .email("test@example.com")
                .firstName("Test")
                .lastName("User")
                .build();

        when(userService.getCurrentLoggedUser()).thenReturn(currentUser);
        when(projectRepository.findById(1)).thenReturn(Optional.of(project));
    }

    private ZonedDateTime date(int year, int month, int day) {
        return LocalDate.of(year, month, day)
                .atStartOfDay(ZoneOffset.UTC);
    }

    private Issue createIssue(
            Integer id,
            Integer estimation,
            Integer statusId
    ) {
        IssueStatus status = null;

        if (statusId != null) {
            status = new IssueStatus();
            status.setId(statusId);
        }

        return Issue.builder()
                .id(id)
                .name("Test issue " + id)
                .estimation(estimation)
                .issueStatus(status)
                .build();
    }

    @Test
    void getSprintReports_returnsCorrectReportForOpenSprint() {
        Issue completedIssue = createIssue(
                1,
                5,
                IssueStatusID.DONE.getStatusID()
        );

        Issue completedWithoutEstimation = createIssue(
                2,
                null,
                IssueStatusID.DONE.getStatusID()
        );

        Issue incompleteIssue = createIssue(3, 8, 999);

        Issue issueWithoutStatus = createIssue(4, 3, null);

        Sprint sprint = Sprint.builder()
                .id(10)
                .name("Sprint 1")
                .startDate(date(2026, 11, 1))
                .endDate(null)
                .project(project)
                .isDone(false)
                .sprintIssues(Set.of(
                        completedIssue,
                        completedWithoutEstimation,
                        incompleteIssue,
                        issueWithoutStatus
                ))
                .build();

        when(sprintRepository.findAllByProject(project))
                .thenReturn(List.of(sprint));

        List<SprintReportDTO> result = reportService.getSprintReports(
                1,
                LocalDate.of(2026, 11, 1),
                LocalDate.of(2026, 11, 30)
        );

        assertEquals(1, result.size());

        SprintReportDTO report = result.get(0);

        assertEquals(1, report.getProjectId());
        assertEquals(10, report.getSprintId());
        assertEquals("Sprint 1", report.getSprintName());
        assertEquals(LocalDate.of(2026, 11, 1), report.getStartDate());
        assertNull(report.getEndDate());

        assertEquals(2, report.getCompletedTasks());
        assertEquals(2, report.getIncompleteTasks());
        assertEquals(5, report.getVelocity());

        verify(sprintHistoryRepository, never())
                .findAllBySprintId(anyInt());
    }

    @Test
    void getSprintReports_returnsOnlySprintsOverlappingDateRange() {
        Sprint overlappingSprint = Sprint.builder()
                .id(1)
                .name("Overlapping")
                .startDate(date(2026, 11, 5))
                .endDate(date(2026, 11, 15))
                .project(project)
                .isDone(false)
                .sprintIssues(Set.of())
                .build();

        Sprint futureSprint = Sprint.builder()
                .id(2)
                .name("Future")
                .startDate(date(2026, 12, 5))
                .project(project)
                .isDone(false)
                .sprintIssues(Set.of())
                .build();

        Sprint pastSprint = Sprint.builder()
                .id(3)
                .name("Past")
                .startDate(date(2026, 9, 1))
                .endDate(date(2026, 9, 15))
                .project(project)
                .isDone(false)
                .sprintIssues(Set.of())
                .build();

        Sprint withoutStartDate = Sprint.builder()
                .id(4)
                .name("Without start date")
                .project(project)
                .isDone(false)
                .sprintIssues(Set.of())
                .build();

        when(sprintRepository.findAllByProject(project))
                .thenReturn(List.of(
                        overlappingSprint,
                        futureSprint,
                        pastSprint,
                        withoutStartDate
                ));

        List<SprintReportDTO> result = reportService.getSprintReports(
                1,
                LocalDate.of(2026, 11, 1),
                LocalDate.of(2026, 11, 30)
        );

        assertEquals(1, result.size());
        assertEquals(1, result.get(0).getSprintId());
    }

    @Test
    void getSprintReports_usesSprintBacklogHistoryForCompletedSprint() {
        Issue issuePresentAtEnd = createIssue(
                1,
                8,
                IssueStatusID.DONE.getStatusID()
        );

        Issue issueStartedAfterEnd = createIssue(
                2,
                5,
                999
        );

        Issue issueRemovedBeforeEnd = createIssue(
                3,
                3,
                999
        );

        ZonedDateTime sprintEnd = date(2026, 11, 15);

        Sprint sprint = Sprint.builder()
                .id(10)
                .name("Completed sprint")
                .startDate(date(2026, 11, 1))
                .endDate(sprintEnd)
                .project(project)
                .isDone(true)
                .sprintIssues(Set.of(issueStartedAfterEnd))
                .build();

        SprintBacklogHistory validHistory =
                SprintBacklogHistory.builder()
                        .sprint(sprint)
                        .issue(issuePresentAtEnd)
                        .startDate(date(2026, 11, 2))
                        .endDate(null)
                        .build();

        SprintBacklogHistory startedTooLate =
                SprintBacklogHistory.builder()
                        .sprint(sprint)
                        .issue(issueStartedAfterEnd)
                        .startDate(date(2026, 11, 20))
                        .endDate(null)
                        .build();

        SprintBacklogHistory removedTooEarly =
                SprintBacklogHistory.builder()
                        .sprint(sprint)
                        .issue(issueRemovedBeforeEnd)
                        .startDate(date(2026, 11, 3))
                        .endDate(date(2026, 11, 10))
                        .build();

        when(sprintRepository.findAllByProject(project))
                .thenReturn(List.of(sprint));

        when(sprintHistoryRepository.findAllBySprintId(10))
                .thenReturn(List.of(
                        validHistory,
                        startedTooLate,
                        removedTooEarly
                ));

        List<SprintReportDTO> result = reportService.getSprintReports(
                1,
                LocalDate.of(2026, 11, 1),
                LocalDate.of(2026, 11, 30)
        );

        assertEquals(1, result.size());

        SprintReportDTO report = result.get(0);

        assertEquals(1, report.getCompletedTasks());
        assertEquals(0, report.getIncompleteTasks());
        assertEquals(8, report.getVelocity());

        verify(sprintHistoryRepository).findAllBySprintId(10);
    }

    @Test
    void getSprintReports_rejectsInvalidDateRange() {
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> reportService.getSprintReports(
                        1,
                        LocalDate.of(2026, 12, 1),
                        LocalDate.of(2026, 11, 1)
                )
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        verifyNoInteractions(projectRepository);
    }

    @Test
    void getSprintReports_rejectsMissingDates() {
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> reportService.getSprintReports(
                        1,
                        null,
                        LocalDate.of(2026, 11, 30)
                )
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        verifyNoInteractions(projectRepository);
    }

    @Test
    void getSprintReports_returnsNotFoundWhenProjectDoesNotExist() {
        when(projectRepository.findById(99))
                .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> reportService.getSprintReports(
                        99,
                        LocalDate.of(2026, 11, 1),
                        LocalDate.of(2026, 11, 30)
                )
        );

        assertEquals(
                HttpStatus.NOT_FOUND,
                exception.getStatusCode()
        );
    }

    @Test
    void getSprintReports_rejectsUserWhoIsNotProjectMember() {
        Project anotherProject = Project.builder()
                .id(2)
                .name("Another project")
                .userIDs(Set.of("different-user-uuid"))
                .build();

        when(projectRepository.findById(2))
                .thenReturn(Optional.of(anotherProject));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> reportService.getSprintReports(
                        2,
                        LocalDate.of(2026, 11, 1),
                        LocalDate.of(2026, 11, 30)
                )
        );

        assertEquals(
                HttpStatus.FORBIDDEN,
                exception.getStatusCode()
        );

        verify(sprintRepository, never())
                .findAllByProject(any(Project.class));
    }
}
