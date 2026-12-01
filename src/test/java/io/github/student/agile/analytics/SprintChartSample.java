package io.github.student.agile.analytics;

import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.domain.SprintIssueEvent;
import io.github.student.agile.resource.domain.dictionary.SprintEventType;

import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.List;

import static io.github.student.agile.resource.domain.dictionary.SprintEventType.ADDED;
import static io.github.student.agile.resource.domain.dictionary.SprintEventType.COMPLETED;
import static io.github.student.agile.resource.domain.dictionary.SprintEventType.ESTIMATION_CHANGED;
import static io.github.student.agile.resource.domain.dictionary.SprintEventType.SCOPE_AT_START;

/**
 * Sample sprint from sections 4.2 and 4.3 of {@code docs/sprint-analytics.md}, shared by the burnup and burndown tests:
 * points at the start, two UTC midnights and the end.
 */
final class SprintChartSample {

    static final ZonedDateTime STARTED_AT = at(2, 9);
    static final ZonedDateTime ENDED_AT = at(4, 12);

    private SprintChartSample() {
    }

    /** A (3), B (5), C (no estimation) at start; D (2) added; A and D completed; A re-estimated after completion. */
    static List<SprintIssueEvent> events(Sprint sprint) {
        return List.of(
                event(sprint, 1, SCOPE_AT_START, 3, STARTED_AT),
                event(sprint, 2, SCOPE_AT_START, 5, STARTED_AT),
                event(sprint, 3, SCOPE_AT_START, null, STARTED_AT),
                event(sprint, 4, ADDED, 2, at(2, 14)),
                event(sprint, 1, COMPLETED, 3, at(3, 10)),
                event(sprint, 4, COMPLETED, 2, at(3, 15)),
                event(sprint, 1, ESTIMATION_CHANGED, 8, at(3, 20)));
    }

    /** Moment in November 2026, UTC. */
    static ZonedDateTime at(int dayOfMonth, int hour) {
        return ZonedDateTime.of(2026, 11, dayOfMonth, hour, 0, 0, 0, ZoneOffset.UTC);
    }

    static SprintIssueEvent event(Sprint sprint, Integer issueId, SprintEventType type, Integer estimation,
                                  ZonedDateTime occurredAt) {
        return SprintIssueEvent.builder()
                .sprint(sprint)
                .issueId(issueId)
                .eventType(type)
                .estimation(estimation)
                .occurredAt(occurredAt)
                .build();
    }
}
