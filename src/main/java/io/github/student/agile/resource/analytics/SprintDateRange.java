package io.github.student.agile.resource.analytics;

import io.github.student.agile.exception.definition.InvalidRequestException;
import io.github.student.agile.resource.domain.Sprint;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;

import static io.github.student.agile.exception.dictionary.ExceptionMessages.SPRINT_DATE_RANGE_INVALID;

/**
 * Date range of the sprint comparison filter (WF-6), see docs/sprint-analytics.md, section "Date filter".
 *
 * <p>Both bounds are optional and inclusive. A sprint is included when it overlaps the range, based on its actual
 * dates ({@code startedAt}, {@code endDate}) converted to days in UTC:</p>
 * <pre>
 * (to == null || startDay &lt;= to) &amp;&amp; (from == null || endDate == null || endDay &gt;= from)
 * </pre>
 * <ul>
 *     <li>a sprint without {@code endDate} is ongoing, i.e. its end is open;</li>
 *     <li>with a given bound, a sprint that has not been started ({@code startedAt == null}) is excluded;</li>
 *     <li>without any bound ({@link #isUnbounded()}) every sprint is included.</li>
 * </ul>
 *
 * @param from first day of the range (inclusive) or {@code null} for no lower bound
 * @param to   last day of the range (inclusive) or {@code null} for no upper bound
 */
public record SprintDateRange(LocalDate from, LocalDate to) {

    /**
     * @throws InvalidRequestException when both bounds are given and {@code from} is after {@code to};
     *                                 {@code from == to} (a one-day range) is valid
     */
    public SprintDateRange {
        if (from != null && to != null && from.isAfter(to)) {
            throw new InvalidRequestException(SPRINT_DATE_RANGE_INVALID);
        }
    }

    /**
     * Validating factory, see {@link #SprintDateRange(LocalDate, LocalDate)}.
     */
    public static SprintDateRange of(LocalDate from, LocalDate to) {
        return new SprintDateRange(from, to);
    }

    /**
     * @return {@code true} when neither {@code from} nor {@code to} is given
     */
    public boolean isUnbounded() {
        return from == null && to == null;
    }

    /**
     * @return whether the sprint overlaps this range, see the class description
     */
    public boolean includes(Sprint sprint) {
        return includes(sprint.getStartedAt(), sprint.getEndDate());
    }

    /**
     * @param startedAt actual start of the sprint, {@code null} when it has not been started
     * @param endDate   actual end of the sprint, {@code null} when it is ongoing (or not started)
     * @return whether a sprint with these dates overlaps this range, see the class description
     */
    public boolean includes(ZonedDateTime startedAt, ZonedDateTime endDate) {
        if (isUnbounded()) {
            return true;
        }
        if (startedAt == null) {
            return false;
        }
        boolean startsNotAfterTo = to == null || !utcDay(startedAt).isAfter(to);
        boolean endsNotBeforeFrom = from == null || endDate == null || !utcDay(endDate).isBefore(from);
        return startsNotAfterTo && endsNotBeforeFrom;
    }

    /**
     * Sprint days are calculated in UTC (docs 1.4), whatever the offset the date was stored with.
     */
    static LocalDate utcDay(ZonedDateTime dateTime) {
        return dateTime.withZoneSameInstant(ZoneOffset.UTC).toLocalDate();
    }
}
