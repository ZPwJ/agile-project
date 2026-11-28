package io.github.student.agile.resource.service;

import java.util.Map;
import java.util.Set;

public interface SprintMetricsService {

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
