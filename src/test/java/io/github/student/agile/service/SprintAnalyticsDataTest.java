package io.github.student.agile.service;

import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.domain.SprintScopeEvent;
import io.github.student.agile.resource.domain.dictionary.SprintScopeEventType;
import io.github.student.agile.resource.service.SprintAnalyticsData;
import io.github.student.agile.resource.service.SprintIssueData;
import org.junit.jupiter.api.Test;

import java.time.ZonedDateTime;
import java.util.List;

import static io.github.student.agile.resource.domain.dictionary.SprintScopeEventType.ADDED;
import static io.github.student.agile.resource.domain.dictionary.SprintScopeEventType.REMOVED;
import static io.github.student.agile.resource.domain.dictionary.SprintScopeEventType.START;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SprintAnalyticsDataTest {

    private static final int SPRINT_ID = 20;

    @Test
    void sprintWithoutScopeEventsHasNoCompleteHistory() {
        assertFalse(data(List.of(issue(1)), List.of()).hasCompleteScopeHistory());
    }

    @Test
    void scopeEventsMatchingSprintIssuesFormCompleteHistory() {
        SprintAnalyticsData data = data(
                List.of(issue(1), issue(3)),
                List.of(
                        event(1, START, "2026-12-01T09:00:00Z"),
                        event(2, START, "2026-12-01T09:00:00Z"),
                        event(3, ADDED, "2026-12-02T10:00:00Z"),
                        event(2, REMOVED, "2026-12-02T11:00:00Z")));

        assertTrue(data.hasCompleteScopeHistory());
    }

    @Test
    void issueReaddedAfterRemovalKeepsHistoryComplete() {
        SprintAnalyticsData data = data(
                List.of(issue(1)),
                List.of(
                        event(1, START, "2026-12-01T09:00:00Z"),
                        event(1, REMOVED, "2026-12-01T15:00:00Z"),
                        event(1, ADDED, "2026-12-02T10:00:00Z")));

        assertTrue(data.hasCompleteScopeHistory());
    }

    @Test
    void sprintIssueWithoutEntryEventMakesHistoryIncomplete() {
        SprintAnalyticsData data = data(
                List.of(issue(1), issue(2), issue(3)),
                List.of(event(3, ADDED, "2026-12-02T10:00:00Z")));

        assertFalse(data.hasCompleteScopeHistory());
    }

    @Test
    void removalOfIssueThatNeverEnteredScopeMakesHistoryIncomplete() {
        SprintAnalyticsData data = data(
                List.of(issue(3)),
                List.of(
                        event(3, ADDED, "2026-12-02T10:00:00Z"),
                        event(1, REMOVED, "2026-12-02T11:00:00Z")));

        assertFalse(data.hasCompleteScopeHistory());
    }

    @Test
    void issueLeavingSprintWithoutRemovedEventMakesHistoryIncomplete() {
        SprintAnalyticsData data = data(
                List.of(issue(1)),
                List.of(
                        event(1, START, "2026-12-01T09:00:00Z"),
                        event(2, START, "2026-12-01T09:00:00Z")));

        assertFalse(data.hasCompleteScopeHistory());
    }

    private SprintAnalyticsData data(List<SprintIssueData> issues, List<SprintScopeEvent> events) {
        return new SprintAnalyticsData(Sprint.builder().id(SPRINT_ID).build(), issues, events);
    }

    private SprintIssueData issue(int issueId) {
        return new SprintIssueData(issueId, 3, false, null);
    }

    private SprintScopeEvent event(int issueId, SprintScopeEventType type, String occurredAt) {
        return SprintScopeEvent.builder()
                .sprintId(SPRINT_ID)
                .issueId(issueId)
                .type(type)
                .estimation(3)
                .occurredAt(ZonedDateTime.parse(occurredAt))
                .build();
    }
}
