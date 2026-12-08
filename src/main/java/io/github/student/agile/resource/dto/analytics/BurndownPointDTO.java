package io.github.student.agile.resource.dto.analytics;

import io.github.student.agile.resource.analytics.SprintChartPoint;

import java.time.ZonedDateTime;

/**
 * Burndown chart point (WF-3), values in story points.
 *
 * @param timestamp     moment of the snapshot, ISO-8601 in UTC (see 1.4 of {@code docs/sprint-analytics.md})
 * @param remainingWork remaining work at that moment ({@code totalScope - completedWork}, see 5.2), never negative;
 *                      rises when the scope grows
 */
public record BurndownPointDTO(
        ZonedDateTime timestamp,
        int remainingWork
) {

    public static BurndownPointDTO from(SprintChartPoint point) {
        return new BurndownPointDTO(point.timestamp(), point.remainingWork());
    }
}
