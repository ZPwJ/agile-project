package io.github.student.agile.resource.controller;

import io.github.student.agile.resource.analytics.SprintReportService;
import io.github.student.agile.resource.dto.analytics.SprintReportDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Sprint analytics endpoints, see {@code docs/sprint-analytics.md}.
 */
@RestController
@RequestMapping("/api/analytics")
@RequiredArgsConstructor
public class SprintAnalyticsRestController {

    private final SprintReportService sprintReportService;

    /** Summary report of a single sprint (WF-1). A non-numeric id returns 400, an unknown sprint 404. */
    @GetMapping("/sprints/{sprintId}/report")
    public ResponseEntity<SprintReportDTO> getSprintReport(@PathVariable Integer sprintId) {
        return ResponseEntity.ok(sprintReportService.getSprintReport(sprintId));
    }
}
