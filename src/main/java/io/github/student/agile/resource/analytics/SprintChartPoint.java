package io.github.student.agile.resource.analytics;

import lombok.Builder;

import java.time.ZonedDateTime;

/**
 * State of the sprint at a given moment; internal result of {@link SprintChartCalculator}.
 *
 * <p>Not a DTO: it is not returned by the API. The calculator computes all three values once and the burndown
 * and burnup endpoints map them to their own response DTOs, so each response contains only the fields
 * of its requirement (WF-3, WF-4).</p>
 *
 * @param timestamp     moment of the snapshot (UTC): sprint start, a UTC midnight or sprint end
 * @param remainingWork totalScope - completedWork; rises when the scope grows - burndown Y axis
 * @param completedWork completed work of issues in scope - burnup Y axis
 * @param totalScope    total sprint scope at that moment - burnup scope line
 */
@Builder
public record SprintChartPoint(
        ZonedDateTime timestamp,
        int remainingWork,
        int completedWork,
        int totalScope
) {
}
