
package io.github.student.agile.analytics;

import io.github.student.agile.analytics.config.ClockConfiguration;
import org.junit.jupiter.api.Test;

import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AnalyticsSkeletonTest {

    @Test
    void clock_usesUtc() {

        assertEquals(
                ZoneOffset.UTC,
                new ClockConfiguration().clock().getZone());
    }
}
