package io.github.student.agile.analytics;

import io.github.student.agile.analytics.config.ClockConfiguration;
import io.github.student.agile.analytics.service.SprintChartServiceImpl;
import io.github.student.agile.analytics.service.SprintComparisonCsvServiceImpl;
import io.github.student.agile.analytics.service.SprintComparisonServiceImpl;
import io.github.student.agile.analytics.service.SprintReportServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Covers the skeleton only. Delete each assertion when the corresponding service is implemented.
 */
class AnalyticsSkeletonTest {

    @Test
    void placeholderServices_answerNotImplemented() {

        assertNotImplemented(() -> new SprintReportServiceImpl().getReport(1));
        assertNotImplemented(() -> new SprintChartServiceImpl().getBurndown(1));
        assertNotImplemented(() -> new SprintChartServiceImpl().getBurnup(1));
        assertNotImplemented(() -> new SprintComparisonServiceImpl().compare(1, null, null));
        assertNotImplemented(() -> new SprintComparisonCsvServiceImpl().export(1, null, null));
    }

    @Test
    void clock_usesUtc() {

        assertEquals(ZoneOffset.UTC, new ClockConfiguration().clock().getZone());
    }

    private void assertNotImplemented(Executable call) {

        ResponseStatusException exception = assertThrows(ResponseStatusException.class, call);
        assertEquals(HttpStatus.NOT_IMPLEMENTED, exception.getStatusCode());
    }
}
