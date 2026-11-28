package io.github.student.agile.service;

import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.domain.SprintIssueEvent;
import io.github.student.agile.resource.domain.dictionary.SprintIssueEventType;
import io.github.student.agile.resource.service.SprintMetrics;
import io.github.student.agile.resource.service.SprintMetricsService;
import io.github.student.agile.resource.service.SprintMetricsServiceImpl;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static io.github.student.agile.resource.domain.dictionary.SprintIssueEventType.ADDED;
import static io.github.student.agile.resource.domain.dictionary.SprintIssueEventType.COMMITTED;
import static io.github.student.agile.resource.domain.dictionary.SprintIssueEventType.COMPLETED;
import static io.github.student.agile.resource.domain.dictionary.SprintIssueEventType.REMOVED;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SprintMetricsEventTest {

    private static final Instant START = Instant.parse("2026-11-28T10:00:00Z");
    private final SprintMetricsService service = new SprintMetricsServiceImpl(ids -> {
        throw new AssertionError("Prefetched events should not require a second read");
    });

    @Test
    void replaysChangesByTimeThenIdAndUsesLatestEntryEstimation() {
        List<SprintIssueEvent> events = List.of(
                event(1, 1, 1, COMMITTED, 5, 0),
                event(2, 1, 1, COMPLETED, 99, 1),
                event(3, 1, 1, REMOVED, 99, 1),
                event(4, 1, 1, ADDED, 8, 1),
                event(5, 1, 2, ADDED, null, 2),
                event(6, 1, 2, COMPLETED, 99, 2),
                event(7, 1, 3, ADDED, -3, 2));

        SprintMetrics beforeSecondCompletion = new SprintMetrics(1, 1, 2, 0L, 8L);
        assertEquals(beforeSecondCompletion, service.calculate(events));
        assertEquals(beforeSecondCompletion, service.calculate(events.reversed()));
        List<SprintIssueEvent> completedAgain = new ArrayList<>(events);
        completedAgain.add(event(8, 1, 1, COMPLETED, 99, 3));
        assertEquals(new SprintMetrics(1, 2, 1, 8L, 0L), service.calculate(completedAgain));
    }

    @Test
    void includesEventsAtEndButIgnoresLaterEventsAndOtherSprints() {
        Sprint sprint = Sprint.builder().id(1).endedAt(START.plusSeconds(2)).build();
        List<SprintIssueEvent> events = List.of(
                event(1, 1, 1, COMMITTED, 5, 0),
                event(2, 2, 1, COMPLETED, 50, 1),
                event(3, 1, 1, COMPLETED, 5, 2),
                event(4, 1, 1, REMOVED, 5, 3),
                event(5, 2, 2, COMMITTED, 50, 0));

        assertEquals(new SprintMetrics(1, 1, 0, 5L, 0L), service.calculate(sprint, events));
        assertThrows(IllegalArgumentException.class, () -> service.calculate(events));
    }

    @Test
    void completedIssueRemovedFromTheScopeLeavesKnownZeroTotals() {
        List<SprintIssueEvent> events = List.of(
                event(1, 1, 1, COMMITTED, 5, 0),
                event(2, 1, 1, COMPLETED, 5, 1),
                event(3, 1, 1, REMOVED, 5, 2));

        assertEquals(new SprintMetrics(1, 0, 0, 0L, 0L), service.calculate(events));
    }

    @Test
    void missingOpeningSnapshotDoesNotTurnPartialHistoryIntoKnownMetrics() {
        SprintMetrics unknown = new SprintMetrics(null, null, null, null, null);
        assertEquals(unknown, service.calculate(List.of()));
        assertEquals(unknown, service.calculate(List.of(event(1, 1, 1, ADDED, 5, 1))));
        Sprint ended = Sprint.builder().id(1).endedAt(START).build();
        assertEquals(unknown, service.calculate(ended, List.of(event(1, 1, 1, COMMITTED, 5, 1))));
    }

    @Test
    void inconsistentScopePreservesKnownOpeningCount() {
        List<SprintIssueEvent> events = List.of(
                event(1, 1, 1, COMMITTED, 5, 0),
                event(2, 1, 2, COMPLETED, 8, 1));

        assertEquals(new SprintMetrics(1, null, null, null, null), service.calculate(events));
    }

    private SprintIssueEvent event(int id, int sprintID, int issueID, SprintIssueEventType type,
                                  Integer estimation, int secondsAfterStart) {
        return SprintIssueEvent.builder().id(id).sprintID(sprintID).issueID(issueID)
                .type(type).estimation(estimation).occurredAt(START.plusSeconds(secondsAfterStart)).build();
    }
}
