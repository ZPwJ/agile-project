package io.github.student.agile.resource.controller;

import io.github.student.agile.exception.definition.BusinessRuleException;
import io.github.student.agile.resource.dto.BurndownDTO;
import io.github.student.agile.resource.dto.BurnupDTO;
import io.github.student.agile.resource.dto.SprintComparisonDTO;
import io.github.student.agile.resource.dto.SprintReportDTO;
import io.github.student.agile.resource.service.SprintAnalyticsService;
import io.swagger.v3.oas.annotations.Operation;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/analytics")
@RequiredArgsConstructor
public class SprintAnalyticsRestController {
    private static final MediaType TEXT_CSV = MediaType.parseMediaType("text/csv; charset=UTF-8");

    private final SprintAnalyticsService sprintAnalyticsService;

    @Operation(summary = "Sprint summary report",
            description = "Initial issue count, done / not done issues, velocity and remaining estimation of a sprint, "
                    + "computed from issue history at the sprint start and close. Unknown sprint returns 404.")
    @GetMapping("/sprints/{sprintId}/report")
    public ResponseEntity<SprintReportDTO> getSprintReport(@PathVariable Integer sprintId) {
        return ResponseEntity.ok(sprintAnalyticsService.getSprintReport(sprintId));
    }

    @Operation(summary = "Sprint burndown data",
            description = "One point per sprint day: remaining story points (estimations of issues in the sprint "
                    + "that are not DONE), computed from issue history. Unknown sprint returns 404.")
    @GetMapping("/sprints/{sprintId}/burndown")
    public ResponseEntity<BurndownDTO> getSprintBurndown(@PathVariable Integer sprintId) {
        return ResponseEntity.ok(sprintAnalyticsService.getSprintBurndown(sprintId));
    }

    @Operation(summary = "Sprint burnup data",
            description = "One point per sprint day: cumulative completed work (estimations of DONE issues of this sprint) "
                    + "and total scope (estimations of all issues in the sprint that day, including issues added or removed "
                    + "during the sprint), computed from issue history. totalScope is null when the sprint has no history "
                    + "(data from before migration V3). Unknown sprint returns 404.")
    @GetMapping("/sprints/{sprintId}/burnup")
    public ResponseEntity<BurnupDTO> getSprintBurnup(@PathVariable Integer sprintId) {
        return ResponseEntity.ok(sprintAnalyticsService.getSprintBurnup(sprintId));
    }

    @Operation(summary = "Compare project sprints",
            description = "Compares sprints belonging to a project (velocity, completion rate, issue counts) "
                    + "with optional inclusive date filtering (from / to in ISO YYYY-MM-DD format). "
                    + "Unknown project returns 404; invalid date range (from > to) returns 400.")
    @GetMapping("/projects/{projectId}/sprint-comparison")
    public ResponseEntity<SprintComparisonDTO> compareProjectSprints(
            @PathVariable Integer projectId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ResponseEntity.ok(sprintAnalyticsService.compareProjectSprints(projectId, from, to));
    }

    @Operation(summary = "Export sprint report to CSV",
            description = "Exports sprint report metrics as a downloadable CSV file (text/csv). "
                    + "Supports format=csv (default). Unsupported format returns 400; unknown sprint returns 404.")
    @GetMapping(value = "/sprints/{sprintId}/report/export", produces = "text/csv")
    public ResponseEntity<String> exportSprintReport(
            @PathVariable Integer sprintId,
            @RequestParam(defaultValue = "csv") String format) {
        validateCsvFormat(format);
        String csv = sprintAnalyticsService.exportSprintReportCsv(sprintId);
        return ResponseEntity.ok()
                .contentType(TEXT_CSV)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"sprint-" + sprintId + "-report.csv\"")
                .body(csv);
    }

    @Operation(summary = "Export project sprint comparison to CSV",
            description = "Exports project sprint comparison metrics as a downloadable CSV file (text/csv) "
                    + "with optional date filtering (from / to). Unsupported format or invalid date range returns 400; "
                    + "unknown project returns 404.")
    @GetMapping(value = "/projects/{projectId}/sprint-comparison/export", produces = "text/csv")
    public ResponseEntity<String> exportProjectSprintComparison(
            @PathVariable Integer projectId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "csv") String format) {
        validateCsvFormat(format);
        String csv = sprintAnalyticsService.exportProjectSprintsComparisonCsv(projectId, from, to);
        return ResponseEntity.ok()
                .contentType(TEXT_CSV)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"project-" + projectId + "-sprint-comparison.csv\"")
                .body(csv);
    }

    private void validateCsvFormat(String format) {
        if (!"csv".equalsIgnoreCase(format)) {
            throw new BusinessRuleException("Unsupported export format '" + format + "'. Supported format: csv");
        }
    }
}