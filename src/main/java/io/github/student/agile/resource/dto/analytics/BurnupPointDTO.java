package io.github.student.agile.resource.dto.analytics;

import io.github.student.agile.resource.analytics.SprintChartPoint;

import java.time.ZonedDateTime;

/**
 * Burnup chart point (WF-4), values in story points.
 *
 * @param timestamp     moment of the snapshot, ISO-8601 in UTC (see 1.4 of {@code docs/sprint-analytics.md})
 * @param completedWork completed work of issues in scope at that moment
 * @param totalScope    total sprint scope at that moment (scope line)
 */
public record BurnupPointDTO(
        ZonedDateTime timestamp,
        int completedWork,
        int totalScope
) {

    public static BurnupPointDTO from(SprintChartPoint point) {
        return new BurnupPointDTO(point.timestamp(), point.completedWork(), point.totalScope());
    }
}
