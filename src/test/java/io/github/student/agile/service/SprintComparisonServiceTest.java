package io.github.student.agile.service;

import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.domain.SprintIssueEvent;
import io.github.student.agile.resource.domain.dictionary.SprintIssueEventType;
import io.github.student.agile.resource.dto.SprintComparisonDTO;
import io.github.student.agile.resource.dto.SprintFilter;
import io.github.student.agile.resource.dto.SprintReportDTO;
import io.github.student.agile.resource.dto.SprintSummaryDTO;
import io.github.student.agile.resource.dto.UserDTO;
import io.github.student.agile.resource.repository.ProjectRepository;
import io.github.student.agile.resource.repository.SprintRepository;
import io.github.student.agile.resource.service.SprintComparisonServiceImpl;
import io.github.student.agile.resource.service.SprintEventReader;
import io.github.student.agile.resource.service.SprintMetrics;
import io.github.student.agile.resource.service.SprintMetricsService;
import io.github.student.agile.resource.service.SprintReportAccess;
import io.github.student.agile.resource.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static io.github.student.agile.resource.domain.dictionary.SprintIssueEventType.COMMITTED;
import static io.github.student.agile.resource.domain.dictionary.SprintIssueEventType.COMPLETED;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.http.HttpStatus.FORBIDDEN;
import static org.springframework.http.HttpStatus.NOT_FOUND;

@ExtendWith(MockitoExtension.class)
class SprintComparisonServiceTest {

    private static final int PROJECT_ID = 2;
    private static final Instant START = Instant.parse("2026-11-28T10:00:00Z");
    private static final Instant NOW = Instant.parse("2026-12-20T12:00:00Z");
    private static final SprintFilter NO_FILTER = SprintFilter.of(null, null);
    private static final SprintFilter NOVEMBER = SprintFilter.of("2026-11-01", "2026-11-30");
    private static final SprintMetrics UNKNOWN = new SprintMetrics(null, null, null, null, null);

    @Mock
    private ProjectRepository projectRepository;
    @Mock
    private SprintRepository sprintRepository;
    @Mock
    private SprintEventReader eventReader;
    @Mock
    private SprintMetricsService metricsService;
    @Mock
    private UserService userService;

    private SprintComparisonServiceImpl service;
    private Project project;

    @BeforeEach
    void setUp() {
        service = new SprintComparisonServiceImpl(projectRepository, sprintRepository, eventReader, metricsService,
                new SprintReportAccess(sprintRepository, userService), Clock.fixed(NOW, ZoneOffset.UTC));
        project = Project.builder().id(PROJECT_ID).projectOwner("owner").userIDs(Set.of("member")).build();
    }

    @Test
    void mapsSprintsInRepositoryOrderIncludingSprintsWithoutCompletedWorkOrHistory() {
        Sprint completed = sprint(1, true, START, START.plusSeconds(60));
        Sprint nothingDone = sprint(2, true, START.plusSeconds(120), START.plusSeconds(180));
        Sprint withoutHistory = sprint(3, false, null, null);
        SprintIssueEvent committed = event(1, 10, COMMITTED, 3);
        SprintIssueEvent done = event(1, 10, COMPLETED, 3);
        SprintIssueEvent notDone = event(2, 11, COMMITTED, 5);
        caller("member");
        when(sprintRepository.findStartedByProjectOrdered(project))
                .thenReturn(List.of(completed, nothingDone, withoutHistory));
        when(eventReader.findBySprintIDs(List.of(1, 2, 3))).thenReturn(List.of(committed, notDone, done));
        when(metricsService.calculate(completed, List.of(committed, done)))
                .thenReturn(new SprintMetrics(1, 1, 0, 3L, 0L));
        when(metricsService.calculate(nothingDone, List.of(notDone)))
                .thenReturn(new SprintMetrics(1, 0, 1, 0L, 5L));
        when(metricsService.calculate(withoutHistory, List.of()))
                .thenReturn(new SprintMetrics(null, null, null, null, null));

        assertEquals(new SprintComparisonDTO(PROJECT_ID, "STORY_POINTS", List.of(
                new SprintSummaryDTO(1, "Sprint 1", SprintReportDTO.Status.COMPLETED,
                        START, START.plusSeconds(60), 1, 0, 3L, true),
                new SprintSummaryDTO(2, "Sprint 2", SprintReportDTO.Status.COMPLETED,
                        START.plusSeconds(120), START.plusSeconds(180), 0, 1, 0L, true),
                new SprintSummaryDTO(3, "Sprint 3", SprintReportDTO.Status.ACTIVE,
                        null, null, null, null, null, false))),
                service.compare(PROJECT_ID, NO_FILTER));
    }

    @Test
    void readsEventsOfAllSprintsWithOneCallAndKeepsSprintsIsolated() {
        Sprint first = sprint(1, true, START, START.plusSeconds(60));
        Sprint second = sprint(2, true, START.plusSeconds(120), START.plusSeconds(180));
        SprintIssueEvent firstCommitted = event(1, 10, COMMITTED, 3);
        SprintIssueEvent secondCommitted = event(2, 20, COMMITTED, 8);
        SprintIssueEvent firstDone = event(1, 10, COMPLETED, 3);
        SprintIssueEvent secondDone = event(2, 20, COMPLETED, 8);
        caller("owner");
        when(sprintRepository.findStartedByProjectOrdered(project)).thenReturn(List.of(first, second));
        when(eventReader.findBySprintIDs(List.of(1, 2)))
                .thenReturn(List.of(firstCommitted, secondCommitted, firstDone, secondDone));
        when(metricsService.calculate(first, List.of(firstCommitted, firstDone)))
                .thenReturn(new SprintMetrics(1, 1, 0, 3L, 0L));
        when(metricsService.calculate(second, List.of(secondCommitted, secondDone)))
                .thenReturn(new SprintMetrics(1, 1, 0, 8L, 0L));

        List<SprintSummaryDTO> sprints = service.compare(PROJECT_ID, NO_FILTER).sprints();

        assertEquals(3L, sprints.get(0).velocity());
        assertEquals(8L, sprints.get(1).velocity());
        verify(eventReader, times(1)).findBySprintIDs(any());
        // calculate(Sprint) reads the events of one sprint, which would be one query per sprint.
        verify(metricsService, never()).calculate(any(Sprint.class));
    }

    @Test
    void projectWithoutStartedSprintsReturnsAnEmptyList() {
        caller("member");
        when(sprintRepository.findStartedByProjectOrdered(project)).thenReturn(List.of());

        SprintComparisonDTO comparison = service.compare(PROJECT_ID, NO_FILTER);

        assertEquals(PROJECT_ID, comparison.projectID());
        assertTrue(comparison.sprints().isEmpty());
        verifyNoInteractions(metricsService);
    }

    @Test
    void missingProjectReturnsNotFoundWithoutReadingSprints() {
        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.empty());

        assertEquals(NOT_FOUND, assertThrows(ResponseStatusException.class,
                () -> service.compare(PROJECT_ID, NO_FILTER)).getStatusCode());
        verifyNoInteractions(userService, sprintRepository, eventReader, metricsService);
    }

    @Test
    void nonMemberCannotReadSprints() {
        caller("outsider");

        assertEquals(FORBIDDEN, assertThrows(ResponseStatusException.class,
                () -> service.compare(PROJECT_ID, NO_FILTER)).getStatusCode());
        verifyNoInteractions(sprintRepository, eventReader, metricsService);
    }

    @Test
    void tokenWithoutProjectIdentityIsRejected() {
        caller(null);

        assertEquals(FORBIDDEN, assertThrows(ResponseStatusException.class,
                () -> service.compare(PROJECT_ID, NO_FILTER)).getStatusCode());
        verifyNoInteractions(sprintRepository, eventReader, metricsService);
    }

    @Test
    void acceptanceBoundariesIncludeSprintsTouchingTheFirstOrLastDay() {
        Sprint endsOnFromDay = completed(1, at("2026-10-18T08:00:00Z"), at("2026-11-01T16:00:00Z"));
        Sprint endsTheDayBefore = completed(2, at("2026-10-18T08:00:00Z"), at("2026-10-31T23:59:59Z"));
        Sprint startsOnToDay = completed(3, at("2026-11-30T08:00:00Z"), at("2026-12-14T16:00:00Z"));
        Sprint startsTheDayAfter = completed(4, at("2026-12-01T00:00:00Z"), at("2026-12-14T16:00:00Z"));

        assertEquals(List.of(1, 3), matching(NOVEMBER, endsOnFromDay, endsTheDayBefore, startsOnToDay, startsTheDayAfter));
        // Events are read only for the sprints that passed the filter.
        verify(eventReader).findBySprintIDs(List.of(1, 3));
    }

    @Test
    void sprintMatchesWhenAnyPartOfItOverlapsTheRange() {
        Sprint inside = completed(5, at("2026-11-03T08:00:00Z"), at("2026-11-17T16:00:00Z"));
        Sprint startsBefore = completed(6, at("2026-10-20T08:00:00Z"), at("2026-11-05T16:00:00Z"));
        Sprint endsAfter = completed(7, at("2026-11-25T08:00:00Z"), at("2026-12-09T16:00:00Z"));
        Sprint spansTheRange = completed(8, at("2026-10-25T08:00:00Z"), at("2026-12-10T16:00:00Z"));
        Sprint before = completed(9, at("2026-10-01T08:00:00Z"), at("2026-10-15T16:00:00Z"));
        Sprint after = completed(10, at("2026-12-02T08:00:00Z"), at("2026-12-12T16:00:00Z"));

        assertEquals(List.of(5, 6, 7, 8), matching(NOVEMBER, inside, startsBefore, endsAfter, spansTheRange, before, after));
    }

    @Test
    void activeSprintLastsUntilNow() {
        Sprint activeSinceLateNovember = active(11, at("2026-11-20T08:00:00Z"));
        Sprint activeSinceOctober = active(12, at("2026-10-01T08:00:00Z"));

        assertEquals(List.of(11), matching(NOVEMBER, activeSinceLateNovember));
        assertEquals(List.of(), matching(SprintFilter.of("2026-11-01", "2026-11-15"), activeSinceLateNovember));
        assertEquals(List.of(12), matching(SprintFilter.of("2026-11-01", "2026-11-15"), activeSinceOctober));
        // NOW is 2026-12-20: the active sprint reaches the 15th but not the 21st.
        assertEquals(List.of(11), matching(SprintFilter.of("2026-12-15", null), activeSinceLateNovember));
        assertEquals(List.of(), matching(SprintFilter.of("2026-12-21", null), activeSinceLateNovember));
    }

    @Test
    void sprintWithoutRecordedStartIsListedOnlyWithoutBounds() {
        Sprint legacy = completed(13, null, at("2026-11-15T16:00:00Z"));

        assertEquals(List.of(13), matching(NO_FILTER, legacy));
        assertEquals(List.of(), matching(NOVEMBER, legacy));
        assertEquals(List.of(), matching(SprintFilter.of(null, "2026-11-30"), legacy));
    }

    @Test
    void missingBoundLeavesThatSideOpen() {
        Sprint early = completed(14, at("2026-11-01T08:00:00Z"), at("2026-11-05T16:00:00Z"));
        Sprint middle = completed(15, at("2026-11-08T08:00:00Z"), at("2026-11-12T16:00:00Z"));
        Sprint late = completed(16, at("2026-11-11T08:00:00Z"), at("2026-11-20T16:00:00Z"));

        assertEquals(List.of(15, 16), matching(SprintFilter.of("2026-11-10", null), early, middle, late));
        assertEquals(List.of(14, 15), matching(SprintFilter.of(null, "2026-11-10"), early, middle, late));
    }

    @Test
    void extremeBoundsDoNotFail() {
        Sprint sprint = completed(17, at("2026-11-03T08:00:00Z"), at("2026-11-17T16:00:00Z"));

        assertEquals(List.of(17), matching(new SprintFilter(LocalDate.MIN, LocalDate.MAX), sprint));
    }

    private List<Integer> matching(SprintFilter filter, Sprint... sprints) {
        caller("member");
        when(sprintRepository.findStartedByProjectOrdered(project)).thenReturn(List.of(sprints));
        lenient().when(metricsService.calculate(any(Sprint.class), anyList())).thenReturn(UNKNOWN);
        return service.compare(PROJECT_ID, filter).sprints().stream().map(SprintSummaryDTO::sprintID).toList();
    }

    private Sprint completed(int id, Instant startedAt, Instant endedAt) {
        return sprint(id, true, startedAt, endedAt);
    }

    private Sprint active(int id, Instant startedAt) {
        return sprint(id, false, startedAt, null);
    }

    private static Instant at(String instant) {
        return Instant.parse(instant);
    }

    private Sprint sprint(int id, boolean completed, Instant startedAt, Instant endedAt) {
        return Sprint.builder().id(id).name("Sprint " + id).project(project)
                .active(!completed).isDone(completed).startedAt(startedAt).endedAt(endedAt).build();
    }

    private static SprintIssueEvent event(int sprintID, int issueID, SprintIssueEventType type, Integer estimation) {
        return SprintIssueEvent.builder().sprintID(sprintID).issueID(issueID).type(type)
                .estimation(estimation).occurredAt(START).build();
    }

    private void caller(String username) {
        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.of(project));
        when(userService.getCurrentLoggedUser()).thenReturn(UserDTO.builder().uuid(username).build());
    }
}
