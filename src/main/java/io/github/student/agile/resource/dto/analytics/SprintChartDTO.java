package io.github.student.agile.resource.dto.analytics;

import lombok.Builder;

import java.util.List;

/**
 * Response of the burndown and burnup endpoints.
 *
 * @param <P>              point type of the chart: {@link BurndownPointDTO} or {@link BurnupPointDTO}
 * @param unit             unit of the point values, always {@code STORY_POINTS}
 * @param historyAvailable {@code false} when the sprint start was not recorded (see 1.3 of
 *                         {@code docs/sprint-analytics.md}); {@code points} is then empty instead of guessed data
 * @param points           points in chronological order
 */
@Builder
public record SprintChartDTO<P>(
        Integer sprintId,
        String unit,
        boolean historyAvailable,
        List<P> points
) {
}
