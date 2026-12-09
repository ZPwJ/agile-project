package io.github.student.agile.service;

import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.IssueStatus;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.domain.SprintBacklogHistory;
import io.github.student.agile.resource.domain.dictionary.IssueStatusEnum;
import io.github.student.agile.resource.dto.analytics.BurndownChartDTO;
import io.github.student.agile.resource.dto.analytics.BurnupChartDTO;
import io.github.student.agile.resource.repository.IssueRepository;
import io.github.student.agile.resource.repository.SprintRepository;
import io.github.student.agile.resource.service.SprintAnalyticsServiceImpl;
import io.github.student.agile.resource.service.SprintHistoryService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SprintAnalyticsServiceImplTest {

    @Mock
    private SprintRepository sprintRepository;

    @Mock
    private IssueRepository issueRepository;

    @Mock
    private SprintHistoryService sprintHistoryService;

    @InjectMocks
    private SprintAnalyticsServiceImpl sprintAnalyticsService;

    private SprintBacklogHistory historyEntry(Issue issue) {
        SprintBacklogHistory entry = new SprintBacklogHistory();
        entry.setIssue(issue);
        return entry;
    }

    @Test
    void shouldThrowNotFoundWhenSprintDoesNotExist() {
        when(sprintRepository.findById(999)).thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> sprintAnalyticsService.getBurndownChart(999)
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
    }

    @Test
    void shouldReturnEmptyPointsWhenSprintHasNoStartDate() {
        Sprint sprint = Sprint.builder()
                .id(1)
                .name("Sprint bez daty")
                .startDate(null)
                .active(false)
                .isDone(false)
                .build();

        Issue issue = Issue.builder().estimation(5).build();

        when(sprintRepository.findById(1)).thenReturn(Optional.of(sprint));
        when(issueRepository.findAllBySprint(sprint)).thenReturn(List.of(issue));

        BurndownChartDTO result = sprintAnalyticsService.getBurndownChart(1);

        assertEquals(1, result.sprintId());
        assertEquals("Sprint bez daty", result.sprintName());
        assertEquals("STORY_POINTS", result.unit());
        assertEquals(5, result.initialScope());
        assertTrue(result.points().isEmpty());
        verifyNoInteractions(sprintHistoryService);
    }

    @Test
    void shouldReturnEmptyPointsWhenSprintHasDatesButIsNotStarted() {
        ZoneId zone = ZoneId.systemDefault();
        LocalDate futureStart = LocalDate.now(zone).plusDays(5);
        LocalDate futureEnd = futureStart.plusDays(4);

        Sprint sprint = Sprint.builder()
                .id(4)
                .name("Niezaczety sprint z datami")
                .startDate(futureStart.atTime(8, 15).atZone(zone))
                .endDate(futureEnd.atTime(16, 0).atZone(zone))
                .active(false)
                .isDone(false)
                .build();

        Issue plannedIssue = Issue.builder().estimation(4).build();

        when(sprintRepository.findById(4)).thenReturn(Optional.of(sprint));
        when(issueRepository.findAllBySprint(sprint)).thenReturn(List.of(plannedIssue));

        BurndownChartDTO burndown = sprintAnalyticsService.getBurndownChart(4);
        BurnupChartDTO burnup = sprintAnalyticsService.getBurnupChart(4);

        assertEquals(4, burndown.initialScope());
        assertTrue(burndown.points().isEmpty());
        assertTrue(burnup.points().isEmpty());
        verifyNoInteractions(sprintHistoryService);
    }

    @Test
    void shouldReturnZeroRemainingWorkForEmptySprint() {
        LocalDate start = LocalDate.now().minusDays(2);
        Sprint sprint = Sprint.builder()
                .id(2)
                .name("Pusty sprint")
                .startDate(start.atStartOfDay(ZoneId.systemDefault()))
                .active(true)
                .isDone(false)
                .build();

        when(sprintRepository.findById(2)).thenReturn(Optional.of(sprint));
        when(sprintHistoryService.getIssuesForSprint(eq(2), any(ZonedDateTime.class)))
                .thenReturn(Collections.emptyList());

        BurndownChartDTO result = sprintAnalyticsService.getBurndownChart(2);

        assertEquals(0, result.initialScope());
        assertEquals(3, result.points().size());
        assertTrue(result.points().stream().allMatch(p -> p.remainingWork() == 0));
    }

    @Test
    void shouldCapActiveSprintAtTodayWhenPlannedEndDateIsInFuture() {
        ZoneId zone = ZoneId.systemDefault();
        LocalDate today = LocalDate.now(zone);
        LocalDate start = today.minusDays(2);
        LocalDate futureEnd = today.plusDays(2);

        Sprint sprint = Sprint.builder()
                .id(30)
                .name("Aktywny sprint")
                .startDate(start.atTime(8, 15).atZone(zone))
                .endDate(futureEnd.atTime(16, 0).atZone(zone))
                .active(true)
                .isDone(false)
                .build();

        IssueStatus inProgressStatus = new IssueStatus(2, IssueStatusEnum.IN_PROGRESS);
        Issue openIssue = Issue.builder()
                .estimation(6)
                .issueStatus(inProgressStatus)
                .build();

        when(sprintRepository.findById(30)).thenReturn(Optional.of(sprint));
        when(sprintHistoryService.getIssuesForSprint(eq(30), any(ZonedDateTime.class)))
                .thenReturn(List.of(historyEntry(openIssue)));

        BurndownChartDTO result = sprintAnalyticsService.getBurndownChart(30);

        assertEquals(6, result.initialScope());
        assertEquals(3, result.points().size());
        assertEquals(start, result.points().get(0).date());
        assertEquals(today, result.points().get(2).date());
    }

    @Test
    void shouldCalculateBurndownChronologicallyAndRespectSprintEndDate() {
        ZoneId zone = ZoneId.systemDefault();
        LocalDate day1 = LocalDate.of(2026, 11, 10);
        LocalDate day2 = LocalDate.of(2026, 11, 11);
        LocalDate day3 = LocalDate.of(2026, 11, 12);

        Sprint sprint = Sprint.builder()
                .id(3)
                .name("Sprint 3")
                .startDate(day1.atTime(8, 0).atZone(zone))
                .endDate(day3.atTime(16, 0).atZone(zone))
                .active(false)
                .isDone(true)
                .build();

        IssueStatus doneStatus = new IssueStatus(5, IssueStatusEnum.DONE);
        IssueStatus inProgressStatus = new IssueStatus(2, IssueStatusEnum.IN_PROGRESS);

        Issue doneDay1 = Issue.builder()
                .estimation(5)
                .issueStatus(doneStatus)
                .doneDate(day1.atTime(14, 0).atZone(zone))
                .build();

        Issue doneDay2Fallback = Issue.builder()
                .estimation(8)
                .issueStatus(doneStatus)
                .doneDate(null)
                .build();
        doneDay2Fallback.setLastModifiedDate(Date.from(day2.atTime(12, 0).atZone(zone).toInstant()));

        Issue inProgress = Issue.builder()
                .estimation(7)
                .issueStatus(inProgressStatus)
                .build();

        Issue noEstimation = Issue.builder()
                .estimation(null)
                .issueStatus(doneStatus)
                .doneDate(day1.atTime(10, 0).atZone(zone))
                .build();

        Issue negativeEstimation = Issue.builder()
                .estimation(-3)
                .issueStatus(inProgressStatus)
                .build();

        List<SprintBacklogHistory> history = List.of(
                historyEntry(doneDay1),
                historyEntry(doneDay2Fallback),
                historyEntry(inProgress),
                historyEntry(noEstimation),
                historyEntry(negativeEstimation)
        );

        when(sprintRepository.findById(3)).thenReturn(Optional.of(sprint));
        when(sprintHistoryService.getIssuesForSprint(eq(3), any(ZonedDateTime.class)))
                .thenReturn(history);

        BurndownChartDTO result = sprintAnalyticsService.getBurndownChart(3);

        assertEquals(20, result.initialScope());
        assertEquals(3, result.points().size());

        assertEquals(day1, result.points().get(0).date());
        assertEquals(15, result.points().get(0).remainingWork());

        assertEquals(day2, result.points().get(1).date());
        assertEquals(7, result.points().get(1).remainingWork());

        assertEquals(day3, result.points().get(2).date());
        assertEquals(7, result.points().get(2).remainingWork());
    }

    @Test
    void shouldQueryJustBeforeCloseOnFinalDayOfCompletedSprint() {
        ZoneId zone = ZoneId.systemDefault();
        LocalDate day1 = LocalDate.of(2026, 11, 26);
        LocalDate day2 = LocalDate.of(2026, 11, 27);
        ZonedDateTime sprintEnd = day2.atTime(16, 0).atZone(zone);
        ZonedDateTime justBeforeClose = sprintEnd.minusSeconds(1);

        Sprint sprint = Sprint.builder()
                .id(22)
                .name("Zakonczony sprint z niedokonczonym zadaniem")
                .startDate(day1.atTime(8, 15).atZone(zone))
                .endDate(sprintEnd)
                .active(false)
                .isDone(true)
                .build();

        IssueStatus doneStatus = new IssueStatus(5, IssueStatusEnum.DONE);
        IssueStatus inProgressStatus = new IssueStatus(2, IssueStatusEnum.IN_PROGRESS);

        Issue completedIssue = Issue.builder()
                .estimation(3)
                .issueStatus(doneStatus)
                .doneDate(day1.atTime(12, 0).atZone(zone))
                .build();

        Issue unfinishedIssue = Issue.builder()
                .estimation(1)
                .issueStatus(inProgressStatus)
                .build();

        List<SprintBacklogHistory> issuesInSprint = List.of(
                historyEntry(completedIssue),
                historyEntry(unfinishedIssue)
        );

        when(sprintRepository.findById(22)).thenReturn(Optional.of(sprint));
        when(sprintHistoryService.getIssuesForSprint(22, day1.atTime(LocalTime.MAX).atZone(zone)))
                .thenReturn(issuesInSprint);
        when(sprintHistoryService.getIssuesForSprint(22, justBeforeClose))
                .thenReturn(issuesInSprint);

        BurndownChartDTO burndown = sprintAnalyticsService.getBurndownChart(22);
        BurnupChartDTO burnup = sprintAnalyticsService.getBurnupChart(22);

        assertEquals(1, burndown.points().get(1).remainingWork());
        assertEquals(3, burnup.points().get(1).completed());
        assertEquals(4, burnup.points().get(1).totalScope());
        verify(sprintHistoryService, times(2)).getIssuesForSprint(22, justBeforeClose);
    }

    @Test
    void shouldThrowNotFoundWhenSprintDoesNotExistForBurnup() {
        when(sprintRepository.findById(999)).thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> sprintAnalyticsService.getBurnupChart(999)
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
    }

    @Test
    void shouldReturnEmptyPointsForBurnupWhenSprintHasNoStartDate() {
        Sprint sprint = Sprint.builder()
                .id(10)
                .name("Sprint bez daty")
                .startDate(null)
                .active(false)
                .isDone(false)
                .build();

        when(sprintRepository.findById(10)).thenReturn(Optional.of(sprint));

        BurnupChartDTO result = sprintAnalyticsService.getBurnupChart(10);

        assertEquals(10, result.sprintId());
        assertEquals("Sprint bez daty", result.sprintName());
        assertEquals("STORY_POINTS", result.unit());
        assertTrue(result.points().isEmpty());
        verifyNoInteractions(sprintHistoryService);
    }

    @Test
    void shouldCalculateBurnupWithDynamicScopeChangesAcrossDays() {
        ZoneId zone = ZoneId.systemDefault();
        LocalDate day1 = LocalDate.of(2026, 11, 1);
        LocalDate day2 = LocalDate.of(2026, 11, 2);
        LocalDate day3 = LocalDate.of(2026, 11, 3);
        ZonedDateTime sprintEnd = day3.atTime(16, 0).atZone(zone);

        Sprint sprint = Sprint.builder()
                .id(11)
                .name("Sprint Burnup")
                .startDate(day1.atTime(8, 0).atZone(zone))
                .endDate(sprintEnd)
                .active(false)
                .isDone(true)
                .build();

        IssueStatus doneStatus = new IssueStatus(5, IssueStatusEnum.DONE);
        IssueStatus inProgressStatus = new IssueStatus(2, IssueStatusEnum.IN_PROGRESS);

        Issue doneDay1 = Issue.builder()
                .estimation(5)
                .issueStatus(doneStatus)
                .doneDate(day1.atTime(14, 0).atZone(zone))
                .build();

        Issue inProgress = Issue.builder()
                .estimation(5)
                .issueStatus(inProgressStatus)
                .build();

        Issue addedOnDay2 = Issue.builder()
                .estimation(8)
                .issueStatus(doneStatus)
                .doneDate(day2.atTime(16, 0).atZone(zone))
                .build();

        when(sprintRepository.findById(11)).thenReturn(Optional.of(sprint));
        when(sprintHistoryService.getIssuesForSprint(11, day1.atTime(LocalTime.MAX).atZone(zone)))
                .thenReturn(List.of(historyEntry(doneDay1), historyEntry(inProgress)));
        when(sprintHistoryService.getIssuesForSprint(11, day2.atTime(LocalTime.MAX).atZone(zone)))
                .thenReturn(List.of(historyEntry(doneDay1), historyEntry(inProgress), historyEntry(addedOnDay2)));
        when(sprintHistoryService.getIssuesForSprint(11, sprintEnd.minusSeconds(1)))
                .thenReturn(List.of(historyEntry(doneDay1), historyEntry(inProgress), historyEntry(addedOnDay2)));

        BurnupChartDTO result = sprintAnalyticsService.getBurnupChart(11);

        assertEquals(11, result.sprintId());
        assertEquals("Sprint Burnup", result.sprintName());
        assertEquals("STORY_POINTS", result.unit());
        assertEquals(3, result.points().size());

        assertEquals(day1, result.points().get(0).date());
        assertEquals(5, result.points().get(0).completed());
        assertEquals(10, result.points().get(0).totalScope());

        assertEquals(day2, result.points().get(1).date());
        assertEquals(13, result.points().get(1).completed());
        assertEquals(18, result.points().get(1).totalScope());

        assertEquals(day3, result.points().get(2).date());
        assertEquals(13, result.points().get(2).completed());
        assertEquals(18, result.points().get(2).totalScope());
    }
}
