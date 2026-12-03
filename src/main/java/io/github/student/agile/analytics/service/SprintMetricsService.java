package io.github.student.agile.analytics.service;

import io.github.student.agile.resource.domain.Sprint;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Shared calculation used by the sprint report, the comparison and the CSV export (#139).
 */
public interface SprintMetricsService {

    /**
     * Loads data for all sprints in bulk (docs/analytics.md, section 3.5).
     *
     * @return metrics by sprint id
     */
    Map<Integer, SprintMetrics> calculate(Collection<Sprint> sprints);

    default SprintMetrics calculate(Sprint sprint) {
        return calculate(List.of(sprint)).get(sprint.getId());
    }
}
