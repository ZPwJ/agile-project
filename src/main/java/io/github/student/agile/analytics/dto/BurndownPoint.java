package io.github.student.agile.analytics.dto;

import java.time.LocalDate;

/**
 * Data point of the sprint burndown chart (WF-3).
 *
 * @param date          calendar day of the sprint point
 * @param remainingWork remaining work in story points at the end of the day (>= 0)
 * @param unit          unit of estimation, always STORY_POINTS
 */
public record BurndownPoint(
        LocalDate date,
        int remainingWork,
        String unit) {

    public static final String STORY_POINTS = "STORY_POINTS";

    public BurndownPoint(LocalDate date, int remainingWork) {
        this(date, remainingWork, STORY_POINTS);
    }
}
