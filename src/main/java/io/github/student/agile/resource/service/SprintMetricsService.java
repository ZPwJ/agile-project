package io.github.student.agile.resource.service;

import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.domain.SprintIssueEvent;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;

public interface SprintMetricsService {

    /** Reads and calculates metrics for one persisted sprint. */
    SprintMetrics calculate(Sprint sprint);

    /** Uses prefetched events, selecting the given sprint and applying its end time. */
    SprintMetrics calculate(Sprint sprint, List<SprintIssueEvent> events);

    /** Replays events of one sprint that have already been limited to the reporting period. */
    SprintMetrics calculate(List<SprintIssueEvent> events);

    /** Replays events of one sprint once, returning a snapshot for each ascending, inclusive cutoff. */
    List<SprintMetrics> calculateAt(List<SprintIssueEvent> events, List<Instant> cutoffs);

    /**
     * Calculates metrics for one sprint. The map contains only issues in scope at the
     * reporting cutoff, with the estimation from their latest entry into scope (possibly null).
     * Completed IDs outside the scope have no effect. The initial count is null if the
     * opening scope cannot be reconstructed. If the reporting scope is unreliable, only
     * the independently verified initial count is returned.
     */
    SprintMetrics calculate(boolean reportingScopeReliable, Integer initialIssueCount,
                            Map<Integer, Integer> estimationsInScope, Set<Integer> completedIssueIDs);
}
