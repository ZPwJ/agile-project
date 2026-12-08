package io.github.student.agile.service;

import io.github.student.agile.exception.definition.SprintNotFoundException;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.domain.SprintIssueEvent;
import io.github.student.agile.resource.dto.BurndownChartDTO;
import io.github.student.agile.resource.dto.BurndownPointDTO;
import io.github.student.agile.resource.dto.BurnupChartDTO;
import io.github.student.agile.resource.dto.BurnupPointDTO;
import io.github.student.agile.resource.mapper.SprintChartDTOMapper;
import io.github.student.agile.resource.repository.SprintIssueEventRepository;
import io.github.student.agile.resource.repository.SprintRepository;
import io.github.student.agile.resource.service.SprintChartService;
import io.github.student.agile.resource.service.SprintChartServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Optional;

import static io.github.student.agile.builder.ProjectBuilder.createProjectEntity;
import static io.github.student.agile.builder.SprintBuilder.createFinishedSprintEntity;
import static io.github.student.agile.builder.SprintBuilder.createSprintEntity;
import static io.github.student.agile.builder.SprintIssueEventBuilder.createSprintIssueEvent;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.SPRINT_DOES_NOT_EXISTS;
import static io.github.student.agile.resource.domain.dictionary.ChartUnit.STORY_POINTS;
import static io.github.student.agile.resource.domain.dictionary.SprintIssueEventType.ADDED;
import static io.github.student.agile.resource.domain.dictionary.SprintIssueEventType.COMPLETED;
import static io.github.student.agile.resource.domain.dictionary.SprintIssueEventType.SCOPE_AT_START;
import static java.lang.Boolean.FALSE;
import static java.lang.Boolean.TRUE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SprintChartServiceTest {

    private static final Integer SPRINT_ID = 7;
    private static final Instant NOW = Instant.parse("2026-01-03T15:00:00Z");
    private static final ZonedDateTime STARTED_AT = ZonedDateTime.parse("2026-01-01T09:00:00Z");
    private static final ZonedDateTime ENDED_AT = ZonedDateTime.parse("2026-01-02T17:00:00Z");

    @Mock
    private SprintRepository sprintRepository;

    @Mock
    private SprintIssueEventRepository sprintIssueEventRepository;

    private SprintChartService sprintChartService;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
        sprintChartService = new SprintChartServiceImpl(sprintRepository, sprintIssueEventRepository, new SprintChartDTOMapper(), clock);
    }

    @Test
    @DisplayName("given non-existent sprint, when getting burndown chart, then throws sprint not found exception")
    void shouldThrowSprintNotFoundWhenSprintDoesNotExist() {
        when(sprintRepository.findById(SPRINT_ID)).thenReturn(Optional.empty());

        Throwable thrown = catchThrowable(() -> sprintChartService.getBurndownChart(SPRINT_ID));

        assertThat(thrown).isInstanceOf(SprintNotFoundException.class).hasMessage(SPRINT_DOES_NOT_EXISTS);
    }

    @Test
    @DisplayName("given sprint not started yet, when getting burndown chart, then returns no points")
    void shouldReturnNoPointsWhenSprintIsNotStarted() {
        givenSprint(createSprintEntity(createProjectEntity(), FALSE));
        givenEvents(List.of());

        BurndownChartDTO chart = sprintChartService.getBurndownChart(SPRINT_ID);

        assertThat(chart.points()).isEmpty();
    }

    @Test
    @DisplayName("given finished sprint, when getting burndown chart, then returns points from actual start day to actual end day")
    void shouldReturnPointsFromStartDayToEndDayWhenSprintIsFinished() {
        givenSprint(finishedSprint());
        givenEvents(List.of());

        BurndownChartDTO chart = sprintChartService.getBurndownChart(SPRINT_ID);

        assertThat(chart.points()).extracting(BurndownPointDTO::date)
                .containsExactly(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 2));
    }

    @Test
    @DisplayName("given active sprint, when getting burndown chart, then returns points up to today")
    void shouldReturnPointsUpToTodayWhenSprintIsActive() {
        givenSprint(activeSprint());
        givenEvents(List.of());

        BurndownChartDTO chart = sprintChartService.getBurndownChart(SPRINT_ID);

        assertThat(chart.points()).extracting(BurndownPointDTO::date)
                .containsExactly(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 2), LocalDate.of(2026, 1, 3));
    }

    @Test
    @DisplayName("given sprint without recorded events, when getting burndown chart, then marks history as unavailable")
    void shouldMarkHistoryAsUnavailableWhenSprintHasNoEvents() {
        givenSprint(finishedSprint());
        givenEvents(List.of());

        BurndownChartDTO chart = sprintChartService.getBurndownChart(SPRINT_ID);

        assertThat(chart.historyAvailable()).isFalse();
    }

    @Test
    @DisplayName("given sprint with events but without scope at start, when getting burndown chart, then marks history as unavailable")
    void shouldMarkHistoryAsUnavailableWhenSprintHasNoScopeAtStartEvent() {
        givenSprint(activeSprint());
        givenEvents(eventsRecordedAfterSprintStart());

        BurndownChartDTO chart = sprintChartService.getBurndownChart(SPRINT_ID);

        assertThat(chart.historyAvailable()).isFalse();
    }

    @Test
    @DisplayName("given sprint with recorded events, when getting burndown chart, then marks history as available")
    void shouldMarkHistoryAsAvailableWhenSprintHasEvents() {
        givenSprint(finishedSprint());
        givenEvents(sprintEvents());

        BurndownChartDTO chart = sprintChartService.getBurndownChart(SPRINT_ID);

        assertThat(chart.historyAvailable()).isTrue();
    }

    @Test
    @DisplayName("given sprint with completed issue, when getting burndown chart, then returns remaining story points per day")
    void shouldReturnRemainingStoryPointsWhenGettingBurndownChart() {
        givenSprint(finishedSprint());
        givenEvents(sprintEvents());

        BurndownChartDTO chart = sprintChartService.getBurndownChart(SPRINT_ID);

        assertThat(chart).extracting(BurndownChartDTO::sprintId, BurndownChartDTO::unit).containsExactly(SPRINT_ID, STORY_POINTS);
        assertThat(chart.points()).extracting(BurndownPointDTO::remaining).containsExactly(8, 3);
    }

    @Test
    @DisplayName("given sprint with completed issue, when getting burnup chart, then returns completed work and total scope per day")
    void shouldReturnCompletedWorkAndTotalScopeWhenGettingBurnupChart() {
        givenSprint(finishedSprint());
        givenEvents(sprintEvents());

        BurnupChartDTO chart = sprintChartService.getBurnupChart(SPRINT_ID);

        assertThat(chart).extracting(BurnupChartDTO::sprintId, BurnupChartDTO::unit).containsExactly(SPRINT_ID, STORY_POINTS);
        assertThat(chart.points()).extracting(BurnupPointDTO::completed, BurnupPointDTO::totalScope)
                .containsExactly(tuple(0, 8), tuple(5, 8));
    }

    private void givenSprint(Sprint sprint) {
        when(sprintRepository.findById(SPRINT_ID)).thenReturn(Optional.of(sprint));
    }

    private void givenEvents(List<SprintIssueEvent> events) {
        when(sprintIssueEventRepository.findAllBySprintIdOrderByOccurredAtAscIdAsc(SPRINT_ID)).thenReturn(events);
    }

    private static Sprint finishedSprint() {
        Sprint sprint = createFinishedSprintEntity(createProjectEntity());
        sprint.setStartedAt(STARTED_AT);
        sprint.setEndedAt(ENDED_AT);
        return sprint;
    }

    private static Sprint activeSprint() {
        Sprint sprint = createSprintEntity(createProjectEntity(), TRUE);
        sprint.setStartedAt(STARTED_AT);
        return sprint;
    }

    private static List<SprintIssueEvent> eventsRecordedAfterSprintStart() {
        return List.of(
                createSprintIssueEvent(3, ADDED, 3, STARTED_AT.plusDays(1)),
                createSprintIssueEvent(1, COMPLETED, 5, STARTED_AT.plusDays(1)));
    }

    private static List<SprintIssueEvent> sprintEvents() {
        return List.of(
                createSprintIssueEvent(1, SCOPE_AT_START, 5, STARTED_AT),
                createSprintIssueEvent(2, SCOPE_AT_START, 3, STARTED_AT),
                createSprintIssueEvent(1, COMPLETED, 5, ENDED_AT.minusHours(1)));
    }
}
