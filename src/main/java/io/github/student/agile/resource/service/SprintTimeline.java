package io.github.student.agile.resource.service;

import io.github.student.agile.resource.domain.Sprint;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Day-by-day timeline of a sprint, shared by all charts (burndown, burnup), so they always
 * show exactly the same days.
 * <ul>
 *   <li>one {@link Day} per calendar day, from the day of {@code startDate} up to {@code endDate},
 *   or up to today when the sprint has no {@code endDate} or is still running before it;</li>
 *   <li>a closed sprint ends at {@code closedAt};</li>
 *   <li>the first day is measured at {@code startDate} (the start point), every next day at the end
 *   of that day (but never later than "now" / {@code closedAt}).</li>
 * </ul>
 */
final class SprintTimeline {

    record Day(LocalDate date, ZonedDateTime moment) {
    }

    private SprintTimeline() {
    }

    
    static List<Day> days(Sprint sprint) {
        ZonedDateTime start = sprint.getStartDate();
        if (start == null) {
            return List.of();
        }

        ZoneId zone = start.getZone();
        ZonedDateTime closedAt = sprint.getClosedAt();
        ZonedDateTime now = closedAt != null ? closedAt : ZonedDateTime.now(zone);
        LocalDate firstDay = start.toLocalDate();
        LocalDate lastDay = now.withZoneSameInstant(zone).toLocalDate();
        if (sprint.getEndDate() != null) {
            LocalDate endDay = sprint.getEndDate().withZoneSameInstant(zone).toLocalDate();
            lastDay = endDay.isBefore(lastDay) ? endDay : lastDay;
        }
        if (lastDay.isBefore(firstDay)) {
            lastDay = firstDay;
        }

        List<Day> days = new ArrayList<>();
        for (LocalDate day = firstDay; !day.isAfter(lastDay); day = day.plusDays(1)) {
            ZonedDateTime moment = day.equals(firstDay) ? start : endOfDay(day, zone, now);
            days.add(new Day(day, moment));
        }
        return days;
    }

    private static ZonedDateTime endOfDay(LocalDate day, ZoneId zone, ZonedDateTime now) {
        ZonedDateTime end = day.plusDays(1).atStartOfDay(zone).minusNanos(1);
        return end.isAfter(now) ? now : end;
    }
}