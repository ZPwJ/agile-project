package io.github.student.agile.service;

import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.domain.SprintIssueEvent;
import io.github.student.agile.resource.domain.dictionary.SprintIssueEventType;
import io.github.student.agile.resource.dto.BurnupDTO;
import io.github.student.agile.resource.dto.BurnupPointDTO;
import io.github.student.agile.resource.dto.UserDTO;
import io.github.student.agile.resource.repository.SprintRepository;
import io.github.student.agile.resource.service.BurnupServiceImpl;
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

import static io.github.student.agile.resource.domain.dictionary.SprintIssueEventType.ADDED;
import static io.github.student.agile.resource.domain.dictionary.SprintIssueEventType.COMMITTED;
import static io.github.student.agile.resource.domain.dictionary.SprintIssueEventType.COMPLETED;
import static io.github.student.agile.resource.domain.dictionary.SprintIssueEventType.REMOVED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class BurnupServiceTest {

    private static final int SPRINT_ID = 7;
    private static final Instant START = Instant.parse("2026-11-27T10:00:00Z");
    private static final Instant MIDNIGHT = Instant.parse("2026-11-28T00:00:00Z");
    private static final Instant SECOND_MIDNIGHT = Instant.parse("2026-11-29T00:00:00Z");
    private static final Instant NOW = SECOND_MIDNIGHT.plusSeconds(60);

    @Test
    void tracksScopeAndCompletedWorkAtEachUtcCutoff() {
        BurnupDTO result = burnup(List.of(
                event(8, 2, REMOVED, 99, SECOND_MIDNIGHT),
                event(4, 2, COMPLETED, 99, START),
                event(1, 1, COMMITTED, 8, START),
                event(2, 2, COMMITTED, 5, START),
                event(3, 3, COMMITTED, null, START),
                event(5, 4, ADDED, 3, MIDNIGHT),
                event(6, 1, REMOVED, 99, MIDNIGHT),
                event(7, 5, ADDED, -5, MIDNIGHT),
                event(9, 4, COMPLETED, 99, NOW),
                event(10, 3, COMPLETED, 99, NOW),
                event(11, 5, COMPLETED, 99, NOW),
                event(12, 6, ADDED, 99, NOW.plusNanos(1))));

        assertThat(result.historyAvailable()).isTrue();
        assertThat(result.points()).containsExactly(
                new BurnupPointDTO(START, 0L, 13L),
                new BurnupPointDTO(MIDNIGHT.minusNanos(1), 5L, 13L),
                new BurnupPointDTO(SECOND_MIDNIGHT.minusNanos(1), 5L, 8L),
                new BurnupPointDTO(NOW, 3L, 3L));
    }

    @Test
    void readdedTaskEntersScopeWithNewEstimationAndWithoutPreviousCompletion() {
        BurnupDTO result = burnup(List.of(
                event(1, 1, COMMITTED, 5, START),
                event(2, 1, COMPLETED, 5, START.plusSeconds(1)),
                event(3, 1, REMOVED, 5, MIDNIGHT),
                event(4, 1, ADDED, 8, SECOND_MIDNIGHT)));

        assertThat(result.historyAvailable()).isTrue();
        assertThat(result.points()).containsExactly(
                new BurnupPointDTO(START, 0L, 5L),
                new BurnupPointDTO(MIDNIGHT.minusNanos(1), 5L, 5L),
                new BurnupPointDTO(SECOND_MIDNIGHT.minusNanos(1), 0L, 0L),
                new BurnupPointDTO(NOW, 0L, 8L));
    }

    @Test
    void completionWithoutScopeEntryMakesTheSeriesUnavailable() {
        BurnupDTO result = burnup(List.of(
                event(1, 1, COMMITTED, 5, START),
                event(2, 2, COMPLETED, 3, MIDNIGHT)));

        assertThat(result.historyAvailable()).isFalse();
        assertThat(result.points()).isEmpty();
    }

    private BurnupDTO burnup(List<SprintIssueEvent> events) {
        SprintRepository sprints = mock(SprintRepository.class);
        UserService users = mock(UserService.class);
        Project project = Project.builder().projectOwner("owner").build();
        Sprint sprint = Sprint.builder().id(SPRINT_ID).project(project).active(true)
                .isDone(false).startedAt(START).build();
        when(sprints.findById(SPRINT_ID)).thenReturn(Optional.of(sprint));
        when(users.getCurrentLoggedUser()).thenReturn(UserDTO.builder().uuid("owner").build());
        SprintEventReader reader = ids -> events;
        SprintChartService charts = new SprintChartService(new SprintReportAccess(sprints, users),
                reader, new SprintMetricsServiceImpl(reader), Clock.fixed(NOW, ZoneOffset.UTC));
        return new BurnupServiceImpl(charts).getBurnup(SPRINT_ID);
    }

    private SprintIssueEvent event(int id, int issueID, SprintIssueEventType type, Integer estimation, Instant time) {
        return SprintIssueEvent.builder().id(id).sprintID(SPRINT_ID).issueID(issueID)
                .type(type).estimation(estimation).occurredAt(time).build();
    }
}
