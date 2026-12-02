package io.github.student.agile.resource.analytics;

import io.github.student.agile.resource.domain.Sprint;

import java.time.ZonedDateTime;
import java.time.chrono.ChronoZonedDateTime;
import java.util.Comparator;

import static java.util.Comparator.naturalOrder;
import static java.util.Comparator.nullsLast;

/**
 * Order of the sprints in the project sprint comparison (WF-5) and in its CSV export (WF-7),
 * see docs/sprint-analytics.md, section "Sprint comparison".
 */
public final class SprintComparisonOrder {

    /**
     * Dates are compared as moments on the time line, so the same moment written in different time zones is equal.
     */
    private static final Comparator<ZonedDateTime> MOMENT_NULLS_LAST = nullsLast(ChronoZonedDateTime.timeLineOrder());

    /**
     * Oldest sprint first:
     * <ol>
     *     <li>actual start ({@code startedAt}) ascending,</li>
     *     <li>then planned start ({@code startDate}) ascending,</li>
     *     <li>then {@code id} ascending, which makes the order deterministic.</li>
     * </ol>
     * A missing value sorts after all present ones on every level, so sprints that have not been started
     * come after the started ones and sprints without any date come last.
     */
    public static final Comparator<Sprint> OLDEST_FIRST = Comparator
            .comparing(Sprint::getStartedAt, MOMENT_NULLS_LAST)
            .thenComparing(Sprint::getStartDate, MOMENT_NULLS_LAST)
            .thenComparing(Sprint::getId, nullsLast(naturalOrder()));

    private SprintComparisonOrder() {
    }
}
