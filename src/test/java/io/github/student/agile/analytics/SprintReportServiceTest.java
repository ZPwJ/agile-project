package io.github.student.agile.analytics;

import io.github.student.agile.analytics.dto.EstimationUnit;
import io.github.student.agile.analytics.dto.SprintReportDTO;
import io.github.student.agile.analytics.dto.SprintState;
import io.github.student.agile.analytics.exception.AnalyticsException;
import io.github.student.agile.analytics.service.ProjectAccessGuard;
import io.github.student.agile.analytics.service.SprintMetrics;
import io.github.student.agile.analytics.service.SprintMetricsService;
import io.github.student.agile.analytics.service.SprintReportServiceImpl;
import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.repository.SprintRepository;
import io.github.student.agile.resource.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.time.ZonedDateTime;
import java.util.Optional;
import java.util.Set;

import static io.github.student.agile.builder.UserBuilder.CURRENT_USER_UUID;
import static io.github.student.agile.builder.UserBuilder.SECOND_USER_UUID;
import static io.github.student.agile.builder.UserBuilder.createAnotherCurrentLoggedInUser;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SprintReportServiceTest {

    @Mock
    private SprintRepository sprintRepository;

    @Mock
    private SprintMetricsService sprintMetricsService;

    @Mock
    private UserService userService;

    private SprintReportServiceImpl service;
    private Project project;
    private Sprint sprint;

    @BeforeEach
    void setUp() {
        service = new SprintReportServiceImpl(
                sprintRepository, new ProjectAccessGuard(userService), sprintMetricsService);
        project = Project.builder()
                .id(3)
                .projectOwner(CURRENT_USER_UUID)
                .userIDs(Set.of(CURRENT_USER_UUID))
                .build();
        sprint = Sprint.builder()
                .id(12)
                .name("Sprint 4")
                .project(project)
                .startDate(ZonedDateTime.parse("2026-03-02T10:00:00+01:00"))
                .endDate(ZonedDateTime.parse("2026-03-05T15:00:00Z"))
                .active(false)
                .isDone(true)
                .build();
    }

    @Test
    void report_combinesSprintDataWithMetrics() {

        givenSprintAndUser(CURRENT_USER_UUID);
        when(sprintMetricsService.calculate(sprint)).thenReturn(new SprintMetrics(true, 3, 2, 1, 5, 8));

        SprintReportDTO report = service.getReport(12);

        assertEquals(SprintReportDTO.builder()
                .sprintId(12)
                .sprintName("Sprint 4")
                .projectId(3)
                .state(SprintState.FINISHED)
                .startDate(ZonedDateTime.parse("2026-03-02T09:00:00Z").toInstant())
                .endDate(ZonedDateTime.parse("2026-03-05T15:00:00Z").toInstant())
                .unit(EstimationUnit.STORY_POINTS)
                .historyAvailable(true)
                .initialIssueCount(3)
                .completedIssueCount(2)
                .incompleteIssueCount(1)
                .velocity(5)
                .incompletePoints(8)
                .build(), report);
    }

    @Test
    void report_keepsUnknownValuesNull() {

        sprint.setStartDate(null);
        sprint.setEndDate(null);
        sprint.setIsDone(false);
        givenSprintAndUser(CURRENT_USER_UUID);
        when(sprintMetricsService.calculate(sprint)).thenReturn(new SprintMetrics(false, null, 0, null, 0, null));

        SprintReportDTO report = service.getReport(12);

        assertEquals(SprintState.PLANNED, report.getState());
        assertNull(report.getStartDate());
        assertNull(report.getEndDate());
        assertNull(report.getInitialIssueCount());
        assertNull(report.getIncompleteIssueCount());
        assertNull(report.getIncompletePoints());
    }

    @Test
    void missingSprint_isNotFound() {

        when(sprintRepository.findById(12)).thenReturn(Optional.empty());

        AnalyticsException exception = assertThrows(AnalyticsException.class, () -> service.getReport(12));

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatus());
        assertEquals("SPRINT_NOT_FOUND", exception.getCode());
        verifyNoInteractions(userService, sprintMetricsService);
    }

    @Test
    void memberWhoIsNotTheOwner_getsReport() {

        project.setUserIDs(Set.of(CURRENT_USER_UUID, SECOND_USER_UUID));
        givenSprintAndUser(SECOND_USER_UUID);
        when(sprintMetricsService.calculate(sprint)).thenReturn(new SprintMetrics(true, 0, 0, 0, 0, 0));

        assertEquals(12, service.getReport(12).getSprintId());
    }

    @Test
    void ownerOutsideTheMemberList_getsReport() {

        project.setUserIDs(null);
        givenSprintAndUser(CURRENT_USER_UUID);
        when(sprintMetricsService.calculate(sprint)).thenReturn(new SprintMetrics(true, 0, 0, 0, 0, 0));

        assertEquals(12, service.getReport(12).getSprintId());
    }

    @Test
    void outsider_isDenied() {

        givenSprintAndUser(SECOND_USER_UUID);

        assertDenied();
    }

    @Test
    void userWithoutName_isDenied() {

        project.setProjectOwner(null);
        givenSprintAndUser(null);

        assertDenied();
    }

    private void givenSprintAndUser(String user) {
        when(sprintRepository.findById(12)).thenReturn(Optional.of(sprint));
        when(userService.getCurrentLoggedUser()).thenReturn(createAnotherCurrentLoggedInUser(user));
    }

    private void assertDenied() {
        AnalyticsException exception = assertThrows(AnalyticsException.class, () -> service.getReport(12));

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatus());
        assertEquals("ACCESS_DENIED", exception.getCode());
        verifyNoInteractions(sprintMetricsService);
    }
}
