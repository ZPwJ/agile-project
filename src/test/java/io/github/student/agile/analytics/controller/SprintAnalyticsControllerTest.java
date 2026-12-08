package io.github.student.agile.analytics.controller;

import io.github.student.agile.analytics.dto.BurndownPoint;
import io.github.student.agile.analytics.dto.BurnupDTO;
import io.github.student.agile.analytics.dto.SprintComparisonDTO;
import io.github.student.agile.analytics.dto.SprintComparisonStatus;
import io.github.student.agile.analytics.dto.SprintReport;
import io.github.student.agile.analytics.service.SprintAnalyticsService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.when;

/**
 * Unit tests of {@link SprintAnalyticsController}: the controller only delegates to
 * {@link SprintAnalyticsService} and builds the CSV download response.
 */
@ExtendWith(MockitoExtension.class)
class SprintAnalyticsControllerTest {

    private static final LocalDate FROM = LocalDate.of(2024, 1, 1);
    private static final LocalDate TO = LocalDate.of(2024, 1, 31);

    @Mock private SprintAnalyticsService analyticsService;

    @InjectMocks private SprintAnalyticsController controller;

    @Test
    void reportComesFromService() {
        SprintReport report = new SprintReport(1, "Sprint", 10, null, null, 3, 2, 1, 5, 8);
        when(analyticsService.getSprintReport(1)).thenReturn(report);

        assertSame(report, controller.getSprintReport(1));
    }

    @Test
    void burndownComesFromService() {
        List<BurndownPoint> points = List.of(new BurndownPoint(FROM, 13));
        when(analyticsService.getSprintBurndown(1)).thenReturn(points);

        assertSame(points, controller.getSprintBurndown(1));
    }

    @Test
    void burnupComesFromService() {
        BurnupDTO burnup = new BurnupDTO(1, "STORY_POINTS", FROM, TO, false, List.of());
        when(analyticsService.getSprintBurnup(1)).thenReturn(burnup);

        assertSame(burnup, controller.getSprintBurnup(1));
    }

    @Test
    void comparisonPassesDateFilterToService() {
        List<SprintComparisonDTO> rows = List.of(new SprintComparisonDTO(
                10, 1, "Sprint", null, null, SprintComparisonStatus.PLANNED, 1, 0, 4, "STORY_POINTS"));
        when(analyticsService.compareSprints(10, FROM, TO)).thenReturn(rows);

        assertSame(rows, controller.compareSprints(10, FROM, TO));
    }

    @Test
    void csvExportIsSentAsUtf8Attachment() {
        String csv = "projectId,sprintId\r\n10,1,Sprint ąę\r\n";
        when(analyticsService.exportSprintsCsv(10, FROM, TO)).thenReturn(csv);

        ResponseEntity<byte[]> response = controller.exportSprintsCsv(10, FROM, TO);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(new MediaType("text", "csv", StandardCharsets.UTF_8), response.getHeaders().getContentType());
        assertEquals("attachment; filename=\"project-10-sprints.csv\"",
                response.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION));
        assertArrayEquals(csv.getBytes(StandardCharsets.UTF_8), response.getBody());
    }
}
