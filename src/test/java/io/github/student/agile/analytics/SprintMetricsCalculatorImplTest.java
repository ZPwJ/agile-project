package io.github.student.agile.analytics;

import io.github.student.agile.resource.analytics.SprintMetricsCalculatorImpl;
import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.IssueStatus;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.domain.SprintIssueEvent;
import io.github.student.agile.resource.domain.dictionary.IssueStatusEnum;
import io.github.student.agile.resource.domain.dictionary.IssueStatusID;
import io.github.student.agile.resource.domain.dictionary.SprintEventType;
import io.github.student.agile.resource.dto.analytics.SprintMetrics;
import org.junit.jupiter.api.Test;

import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;

import static io.github.student.agile.resource.domain.dictionary.SprintEventType.ADDED;
import static io.github.student.agile.resource.domain.dictionary.SprintEventType.COMPLETED;
import static io.github.student.agile.resource.domain.dictionary.SprintEventType.ESTIMATION_CHANGED;
import static io.github.student.agile.resource.domain.dictionary.SprintEventType.REMOVED;
import static io.github.student.agile.resource.domain.dictionary.SprintEventType.SCOPE_AT_START;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SprintMetricsCalculatorImplTest {

    private static final ZonedDateTime SPRINT_START = ZonedDateTime.parse("2026-11-02T09:00:00Z");

    private final SprintMetricsCalculatorImpl calculator = new SprintMetricsCalculatorImpl();
    private final Sprint sprint = Sprint.builder().id(1).name("Sprint 1").build();

    // --- sprint without history (no events) ---

    @Test
    void sprintWithoutIssuesAndHistory_returnsZeros() {
        SprintMetrics metrics = calculator.calculate(sprint, List.of(), List.of());

        assertFalse(metrics.historyAvailable());
        assertNull(metrics.initialIssueCount());
        assertEquals(0, metrics.completedIssueCount());
        assertEquals(0, metrics.uncompletedIssueCount());
        assertEquals(0, metrics.velocity());
        assertEquals(0, metrics.uncompletedEstimation());
    }

    @Test
    void sprintWithoutHistory_usesCurrentIssuesAndUnknownInitialCount() {
        List<Issue> issues = List.of(
                issue(3, IssueStatusID.DONE),
                issue(5, IssueStatusID.IN_PROGRESS),
                issue(2, IssueStatusID.TO_DO));

        SprintMetrics metrics = calculator.calculate(sprint, issues, List.of());

        assertFalse(metrics.historyAvailable());
        assertNull(metrics.initialIssueCount(), "initial scope cannot be determined without history");
        assertEquals(1, metrics.completedIssueCount());
        assertEquals(2, metrics.uncompletedIssueCount());
        assertEquals(3, metrics.velocity());
        assertEquals(7, metrics.uncompletedEstimation());
    }

    @Test
    void sprintWithoutHistory_issuesWithoutEstimationAreCountedButAddNoPoints() {
        List<Issue> issues = List.of(
                issue(null, IssueStatusID.DONE),
                issue(4, IssueStatusID.DONE),
                issue(null, IssueStatusID.CODE_REVIEW));

        SprintMetrics metrics = calculator.calculate(sprint, issues, null);

        assertEquals(2, metrics.completedIssueCount());
        assertEquals(1, metrics.uncompletedIssueCount());
        assertEquals(4, metrics.velocity());
        assertEquals(0, metrics.uncompletedEstimation());
    }

    // --- sprint with history (events) ---

    @Test
    void sprintWithUncompletedIssues_onlyCompletedIssuesIncreaseVelocity() {
        List<SprintIssueEvent> events = events(
                event(1, SCOPE_AT_START, 3),
                event(2, SCOPE_AT_START, 5),
                event(3, SCOPE_AT_START, 8),
                event(1, COMPLETED, 3));

        SprintMetrics metrics = calculator.calculate(sprint, List.of(), events);

        assertTrue(metrics.historyAvailable());
        assertEquals(3, metrics.initialIssueCount());
        assertEquals(1, metrics.completedIssueCount());
        assertEquals(2, metrics.uncompletedIssueCount());
        assertEquals(3, metrics.velocity());
        assertEquals(13, metrics.uncompletedEstimation());
    }

    @Test
    void finishedSprintWithEmptyIssueList_isCalculatedFromEventsOnly() {
        // after the sprint stops its issues are unassigned, so the issue list is empty
        List<SprintIssueEvent> events = events(
                event(1, SCOPE_AT_START, 2),
                event(2, SCOPE_AT_START, 3),
                event(1, COMPLETED, 2),
                event(2, COMPLETED, 3));

        SprintMetrics metrics = calculator.calculate(sprint, List.of(), events);

        assertTrue(metrics.historyAvailable());
        assertEquals(2, metrics.initialIssueCount());
        assertEquals(2, metrics.completedIssueCount());
        assertEquals(0, metrics.uncompletedIssueCount());
        assertEquals(5, metrics.velocity());
        assertEquals(0, metrics.uncompletedEstimation());
    }

    @Test
    void currentIssuesAreIgnoredWhenHistoryExists() {
        List<SprintIssueEvent> events = events(event(1, SCOPE_AT_START, 2));
        List<Issue> currentIssues = List.of(issue(40, IssueStatusID.DONE), issue(50, IssueStatusID.DONE));

        SprintMetrics metrics = calculator.calculate(sprint, currentIssues, events);

        assertEquals(0, metrics.completedIssueCount());
        assertEquals(1, metrics.uncompletedIssueCount());
        assertEquals(0, metrics.velocity());
        assertEquals(2, metrics.uncompletedEstimation());
    }

    @Test
    void issuesWithoutEstimation_areCountedButAddNoPoints() {
        List<SprintIssueEvent> events = events(
                event(1, SCOPE_AT_START, null),
                event(2, SCOPE_AT_START, 5),
                event(3, SCOPE_AT_START, null),
                event(1, COMPLETED, null),
                event(2, COMPLETED, 5));

        SprintMetrics metrics = calculator.calculate(sprint, List.of(), events);

        assertEquals(3, metrics.initialIssueCount());
        assertEquals(2, metrics.completedIssueCount());
        assertEquals(1, metrics.uncompletedIssueCount());
        assertEquals(5, metrics.velocity());
        assertEquals(0, metrics.uncompletedEstimation());
    }

    @Test
    void sprintWhereNoIssueHasEstimation_hasZeroVelocity() {
        List<SprintIssueEvent> events = events(
                event(1, SCOPE_AT_START, null),
                event(2, SCOPE_AT_START, null),
                event(1, COMPLETED, null));

        SprintMetrics metrics = calculator.calculate(sprint, List.of(), events);

        assertEquals(1, metrics.completedIssueCount());
        assertEquals(1, metrics.uncompletedIssueCount());
        assertEquals(0, metrics.velocity());
        assertEquals(0, metrics.uncompletedEstimation());
    }

    @Test
    void estimationChangedAfterCompletion_doesNotChangeVelocity() {
        List<SprintIssueEvent> events = events(
                event(1, SCOPE_AT_START, 3),
                event(1, COMPLETED, 3),
                event(1, ESTIMATION_CHANGED, 13));

        SprintMetrics metrics = calculator.calculate(sprint, List.of(), events);

        assertEquals(3, metrics.velocity());
    }

    @Test
    void estimationChangedBeforeCompletion_isUsedForVelocity() {
        List<SprintIssueEvent> events = events(
                event(1, SCOPE_AT_START, 3),
                event(1, ESTIMATION_CHANGED, 5),
                event(1, COMPLETED, 5));

        SprintMetrics metrics = calculator.calculate(sprint, List.of(), events);

        assertEquals(5, metrics.velocity());
    }

    @Test
    void estimationChangeOfUncompletedIssue_usesLastKnownEstimation() {
        List<SprintIssueEvent> events = events(
                event(1, SCOPE_AT_START, 3),
                event(1, ESTIMATION_CHANGED, 8));

        SprintMetrics metrics = calculator.calculate(sprint, List.of(), events);

        assertEquals(8, metrics.uncompletedEstimation());
    }

    @Test
    void issueAddedDuringSprint_isInScopeButNotInInitialCount() {
        List<SprintIssueEvent> events = events(
                event(1, SCOPE_AT_START, 3),
                event(2, ADDED, 5),
                event(2, COMPLETED, 5));

        SprintMetrics metrics = calculator.calculate(sprint, List.of(), events);

        assertEquals(1, metrics.initialIssueCount());
        assertEquals(1, metrics.completedIssueCount());
        assertEquals(1, metrics.uncompletedIssueCount());
        assertEquals(5, metrics.velocity());
        assertEquals(3, metrics.uncompletedEstimation());
    }

    @Test
    void issueRemovedDuringSprint_isNotCounted() {
        List<SprintIssueEvent> events = events(
                event(1, SCOPE_AT_START, 3),
                event(2, SCOPE_AT_START, 5),
                event(2, REMOVED, 5));

        SprintMetrics metrics = calculator.calculate(sprint, List.of(), events);

        assertEquals(2, metrics.initialIssueCount(), "initial count describes the scope at start");
        assertEquals(0, metrics.completedIssueCount());
        assertEquals(1, metrics.uncompletedIssueCount());
        assertEquals(3, metrics.uncompletedEstimation());
    }

    @Test
    void issueRemovedAfterCompletion_doesNotIncreaseVelocity() {
        List<SprintIssueEvent> events = events(
                event(1, SCOPE_AT_START, 3),
                event(2, SCOPE_AT_START, 5),
                event(2, COMPLETED, 5),
                event(2, REMOVED, 5));

        SprintMetrics metrics = calculator.calculate(sprint, List.of(), events);

        assertEquals(0, metrics.completedIssueCount());
        assertEquals(1, metrics.uncompletedIssueCount());
        assertEquals(0, metrics.velocity());
    }

    @Test
    void issueRemovedAndAddedAgain_isCountedOnce() {
        List<SprintIssueEvent> events = events(
                event(1, SCOPE_AT_START, 3),
                event(1, REMOVED, 3),
                event(1, ADDED, 3),
                event(1, COMPLETED, 3));

        SprintMetrics metrics = calculator.calculate(sprint, List.of(), events);

        assertEquals(1, metrics.completedIssueCount());
        assertEquals(0, metrics.uncompletedIssueCount());
        assertEquals(3, metrics.velocity());
    }

    // --- incomplete history and events of another sprint ---

    @Test
    void eventsWithoutScopeAtStart_areTreatedAsNoHistory() {
        // the sprint was already active when events started to be recorded: only later events exist
        List<Issue> currentIssues = List.of(
                issue(3, IssueStatusID.DONE),
                issue(5, IssueStatusID.TO_DO));
        List<SprintIssueEvent> events = events(
                event(9, ADDED, 7),
                event(9, COMPLETED, 7));

        SprintMetrics metrics = calculator.calculate(sprint, currentIssues, events);

        assertFalse(metrics.historyAvailable());
        assertNull(metrics.initialIssueCount(), "initial scope cannot be determined without a recorded start");
        assertEquals(1, metrics.completedIssueCount());
        assertEquals(1, metrics.uncompletedIssueCount());
        assertEquals(3, metrics.velocity());
        assertEquals(5, metrics.uncompletedEstimation());
    }

    @Test
    void eventsOfAnotherSprint_areRejected() {
        Sprint anotherSprint = Sprint.builder().id(2).name("Sprint 2").build();
        SprintIssueEvent eventOfAnotherSprint = SprintIssueEvent.builder()
                .sprint(anotherSprint)
                .issueId(2)
                .eventType(SCOPE_AT_START)
                .estimation(5)
                .occurredAt(SPRINT_START)
                .build();
        List<SprintIssueEvent> events = List.of(event(1, SCOPE_AT_START, 3), eventOfAnotherSprint);

        assertThrows(IllegalArgumentException.class, () -> calculator.calculate(sprint, List.of(), events));
    }

    // --- helpers ---

    private static Issue issue(Integer estimation, IssueStatusID statusId) {
        IssueStatus status = new IssueStatus(statusId.getStatusID(), IssueStatusEnum.valueOf(statusId.name()));
        return Issue.builder().estimation(estimation).issueStatus(status).build();
    }

    private SprintIssueEvent event(Integer issueId, SprintEventType type, Integer estimation) {
        return SprintIssueEvent.builder()
                .sprint(sprint)
                .issueId(issueId)
                .eventType(type)
                .estimation(estimation)
                .build();
    }

    /** Assigns increasing timestamps, so the events are in chronological order like from the repository. */
    private static List<SprintIssueEvent> events(SprintIssueEvent... events) {
        List<SprintIssueEvent> result = new ArrayList<>();
        for (int i = 0; i < events.length; i++) {
            events[i].setOccurredAt(SPRINT_START.plusHours(i));
            result.add(events[i]);
        }
        return result;
    }
}
