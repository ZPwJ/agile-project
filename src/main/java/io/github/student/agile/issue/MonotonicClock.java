package io.github.student.agile.issue;

import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;

/**
 * Strictly increasing timestamps (microsecond resolution, same as the timestamp(6) columns).
 * Sprint close time and issue history entries are ordered by time, so two events must never
 * share an instant - on a coarse system clock (e.g. Windows) plain ZonedDateTime.now() can tie.
 */
public final class MonotonicClock {

    private static ZonedDateTime last = ZonedDateTime.now().truncatedTo(ChronoUnit.MICROS);

    private MonotonicClock() {
    }

    public static synchronized ZonedDateTime now() {
        ZonedDateTime now = ZonedDateTime.now().truncatedTo(ChronoUnit.MICROS);
        if (!now.isAfter(last)) {
            now = last.plus(1, ChronoUnit.MICROS);
        }
        last = now;
        return now;
    }
}