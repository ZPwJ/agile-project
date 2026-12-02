package io.github.student.agile.service;

import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.dto.SprintReportDTO;
import io.github.student.agile.resource.dto.UserDTO;
import io.github.student.agile.resource.repository.SprintRepository;
import io.github.student.agile.resource.service.SprintMetrics;
import io.github.student.agile.resource.service.SprintMetricsService;
import io.github.student.agile.resource.service.SprintReportAccess;
import io.github.student.agile.resource.service.SprintReportServiceImpl;
import io.github.student.agile.resource.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.FORBIDDEN;
import static org.springframework.http.HttpStatus.NOT_FOUND;

@ExtendWith(MockitoExtension.class)
class SprintReportServiceTest {

    private static final int SPRINT_ID = 1;
    private static final int PROJECT_ID = 2;
    private static final Instant START = Instant.parse("2026-11-28T10:00:00Z");

    @Mock
    private SprintRepository sprintRepository;
    @Mock
    private SprintMetricsService metricsService;
    @Mock
    private UserService userService;
    private SprintReportServiceImpl service;

    private Sprint sprint;

    @BeforeEach
    void setUp() {
        service = new SprintReportServiceImpl(new SprintReportAccess(sprintRepository, userService), metricsService);
        Project project = Project.builder().id(PROJECT_ID).projectOwner("owner").userIDs(Set.of("member")).build();
        sprint = Sprint.builder().id(SPRINT_ID).name("Sprint 1").project(project).build();
    }

    @Test
    void activeReportUsesOnlyTheSelectedSprintAndPreservesKnownMetrics() {
        sprint.setActive(true);
        sprint.setStartedAt(START);
        caller("member");
        when(metricsService.calculate(sprint)).thenReturn(new SprintMetrics(3, null, null, null, null));

        assertEquals(new SprintReportDTO(SPRINT_ID, "Sprint 1", PROJECT_ID, SprintReportDTO.Status.ACTIVE,
                START, null, 3, null, null, null, null, "STORY_POINTS", true),
                service.getSprintReport(SPRINT_ID));
    }

    @Test
    void olderCompletedSprintHasAReportEvenWithoutARecordedStartTime() {
        Instant end = START.plusSeconds(60);
        sprint.setIsDone(true);
        sprint.setEndedAt(end);
        caller("owner");
        when(metricsService.calculate(sprint)).thenReturn(new SprintMetrics(null, null, null, null, null));

        SprintReportDTO report = service.getSprintReport(SPRINT_ID);
        assertEquals(SprintReportDTO.Status.COMPLETED, report.status());
        assertNull(report.startedAt());
        assertEquals(end, report.endedAt());
        assertNull(report.velocity());
        assertFalse(report.historyAvailable());
    }

    @Test
    void missingSprintReturnsNotFoundWithoutReadingMetrics() {
        when(sprintRepository.findById(SPRINT_ID)).thenReturn(Optional.empty());

        assertEquals(NOT_FOUND, assertThrows(ResponseStatusException.class,
                () -> service.getSprintReport(SPRINT_ID)).getStatusCode());
        verifyNoInteractions(userService, metricsService);
    }

    @Test
    void unstartedSprintReturnsConflictWithoutReadingMetrics() {
        caller("owner");

        assertEquals(CONFLICT, assertThrows(ResponseStatusException.class,
                () -> service.getSprintReport(SPRINT_ID)).getStatusCode());
        verifyNoInteractions(metricsService);
    }

    @Test
    void nonMemberCannotReadSprintStateOrMetrics() {
        caller("outsider");

        assertEquals(FORBIDDEN, assertThrows(ResponseStatusException.class,
                () -> service.getSprintReport(SPRINT_ID)).getStatusCode());
        verifyNoInteractions(metricsService);
    }

    @Test
    void tokenWithoutProjectIdentityIsRejected() {
        caller(null);

        assertEquals(FORBIDDEN, assertThrows(ResponseStatusException.class,
                () -> service.getSprintReport(SPRINT_ID)).getStatusCode());
        verifyNoInteractions(metricsService);
    }

    private void caller(String username) {
        when(sprintRepository.findById(SPRINT_ID)).thenReturn(Optional.of(sprint));
        when(userService.getCurrentLoggedUser()).thenReturn(UserDTO.builder().uuid(username).build());
    }
}
