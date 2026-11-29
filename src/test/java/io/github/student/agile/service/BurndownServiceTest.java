package io.github.student.agile.service;

import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.domain.SprintIssueEvent;
import io.github.student.agile.resource.domain.dictionary.SprintIssueEventType;
import io.github.student.agile.resource.dto.BurndownDTO;
import io.github.student.agile.resource.dto.BurndownPointDTO;
import io.github.student.agile.resource.dto.UserDTO;
import io.github.student.agile.resource.repository.SprintRepository;
import io.github.student.agile.resource.service.BurndownServiceImpl;
import io.github.student.agile.resource.service.SprintChartService;
import io.github.student.agile.resource.service.SprintEventReader;
import io.github.student.agile.resource.service.SprintMetricsServiceImpl;
import io.github.student.agile.resource.service.SprintReportAccess;
import io.github.student.agile.resource.service.UserService;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

import static io.github.student.agile.resource.domain.dictionary.SprintIssueEventType.ADDED;
import static io.github.student.agile.resource.domain.dictionary.SprintIssueEventType.COMMITTED;
import static io.github.student.agile.resource.domain.dictionary.SprintIssueEventType.COMPLETED;
import static io.github.student.agile.resource.domain.dictionary.SprintIssueEventType.REMOVED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class BurndownServiceTest {

    private static final int SPRINT_ID = 7;
    private static final Instant START = Instant.parse("2026-11-27T10:00:00Z");
    private static final Instant MIDNIGHT = Instant.parse("2026-11-28T00:00:00Z");
    private static final Instant SECOND_MIDNIGHT = Instant.parse("2026-11-29T00:00:00Z");
    private static final Instant NOW = SECOND_MIDNIGHT.plusSeconds(60);

    @Test
    void replaysDailyScopeChangesAndUsesTheClockForTheActiveSprint() {
        BurndownDTO result = calculate(START, null, false, List.of(
                event(6, 1, REMOVED, 9, SECOND_MIDNIGHT),
                event(3, 2, COMPLETED, 99, START),
                event(1, 1, COMMITTED, 8, START),
                event(2, 2, COMMITTED, 5, START),
                event(5, 2, REMOVED, 99, MIDNIGHT),
                event(4, 3, ADDED, 3, MIDNIGHT),
                event(7, 9, ADDED, 99, NOW.plusNanos(1))));

        assertThat(result.historyAvailable()).isTrue();
        assertThat(result.points()).containsExactly(point(START, 13), point(MIDNIGHT.minusNanos(1), 8),
                point(SECOND_MIDNIGHT.minusNanos(1), 11), point(NOW, 3));
    }

    @Test
    void carriesThePreviousStateAcrossQuietDaysAndUsesTheNewEstimationOnReentry() {
        BurndownDTO result = calculate(START, null, false, List.of(
                event(1, 1, COMMITTED, 5, START),
                event(2, 1, COMPLETED, 5, START.plusSeconds(1)),
                event(3, 1, REMOVED, 5, SECOND_MIDNIGHT),
                event(4, 1, ADDED, 8, SECOND_MIDNIGHT)));

        assertThat(result.historyAvailable()).isTrue();
        assertThat(result.points()).containsExactly(point(START, 5), point(MIDNIGHT.minusNanos(1), 0),
                point(SECOND_MIDNIGHT.minusNanos(1), 0), point(NOW, 8));
    }

    @Test
    void sprintWithNoPositiveEstimationsStillHasPoints() {
        Instant end = START.plusSeconds(1);
        BurndownDTO result = calculate(START, end, true, List.of(
                event(1, 1, COMMITTED, null, START),
                event(2, 2, COMMITTED, -5, START),
                event(3, 1, COMPLETED, null, end)));

        assertThat(result.historyAvailable()).isTrue();
        assertThat(result.points()).containsExactly(point(START, 0), point(end, 0));
    }

    @Test
    void unknownOpeningScopeOrMissingDatesYieldNoPoints() {
        assertThat(calculate(START, null, false, List.of(event(1, 1, ADDED, 5, START)))
                .historyAvailable()).isFalse();
        assertThat(calculate(START, null, false, List.of()).points()).isEmpty();
        assertThat(calculate(null, null, false, List.of()).points()).isEmpty();
        assertThat(calculate(START, null, true, List.of()).points()).isEmpty();
        assertThat(calculate(START, START.minusSeconds(1), true, List.of()).points()).isEmpty();
        assertThat(calculate(START, null, false, List.of(
                event(1, 1, COMMITTED, 5, START), event(2, 1, COMMITTED, 5, START)))
                .points()).isEmpty();
    }

    @Test
    void omitsAllPointsWhenCompletionRevealsAMissingCommitment() {
        BurndownDTO result = calculate(START, null, false, List.of(
                event(1, 1, COMMITTED, 5, START), event(2, 2, COMPLETED, 3, MIDNIGHT)));

        assertThat(result.historyAvailable()).isFalse();
        assertThat(result.points()).isEmpty();
    }

    @Test
    void aCommitmentAfterStartMakesTheOpeningScopeUnreliable() {
        BurndownDTO result = calculate(START, null, false, List.of(
                event(1, 1, COMMITTED, 5, START), event(2, 2, COMMITTED, 3, MIDNIGHT)));

        assertThat(result.historyAvailable()).isFalse();
        assertThat(result.points()).isEmpty();
    }

    @Test
    void activeSnapshotReadDuringStopDoesNotExtendPastActualEnd() {
        Instant beforeStop = MIDNIGHT.minusSeconds(2);
        Instant endedAt = MIDNIGHT.minusSeconds(1);
        AtomicReference<Instant> currentTime = new AtomicReference<>(beforeStop);
        Clock clock = mock(Clock.class);
        when(clock.instant()).thenAnswer(invocation -> currentTime.get());
        SprintRepository sprints = mock(SprintRepository.class);
        when(sprints.findById(SPRINT_ID)).thenAnswer(invocation -> {
            // The report sees the active row, then the stop commits before the read returns.
            currentTime.set(MIDNIGHT.plusSeconds(1));
            return Optional.of(sprint(START, null, false));
        });

        BurndownDTO result = service(sprints, clock, List.of(event(1, 1, COMMITTED, 5, START)))
                .getBurndown(SPRINT_ID);

        assertThat(result.historyAvailable()).isTrue();
        assertThat(result.points()).containsExactly(point(START, 5), point(beforeStop, 5));
        assertThat(result.points()).allMatch(point -> !point.timestamp().isAfter(endedAt));
    }

    private BurndownDTO calculate(Instant start, Instant end, boolean completed, List<SprintIssueEvent> events) {
        SprintRepository sprints = mock(SprintRepository.class);
        when(sprints.findById(SPRINT_ID)).thenReturn(Optional.of(sprint(start, end, completed)));
        return service(sprints, Clock.fixed(NOW, ZoneOffset.UTC), events).getBurndown(SPRINT_ID);
    }

    private Sprint sprint(Instant start, Instant end, boolean completed) {
        Project project = Project.builder().projectOwner("owner").userIDs(Set.of()).build();
        return Sprint.builder().id(SPRINT_ID).project(project).active(!completed)
                .isDone(completed).startedAt(start).endedAt(end).build();
    }

    private BurndownServiceImpl service(SprintRepository sprints, Clock clock, List<SprintIssueEvent> events) {
        UserService users = mock(UserService.class);
        when(users.getCurrentLoggedUser()).thenReturn(UserDTO.builder().uuid("owner").build());
        SprintEventReader reader = ids -> events;
        return new BurndownServiceImpl(new SprintChartService(new SprintReportAccess(sprints, users),
                reader, new SprintMetricsServiceImpl(reader), clock));
    }

    private SprintIssueEvent event(int id, int issueID, SprintIssueEventType type, Integer estimation, Instant time) {
        return SprintIssueEvent.builder().id(id).sprintID(SPRINT_ID).issueID(issueID)
                .type(type).estimation(estimation).occurredAt(time).build();
    }

    private BurndownPointDTO point(Instant timestamp, long remainingPoints) {
        return new BurndownPointDTO(timestamp, remainingPoints);
    }
}
