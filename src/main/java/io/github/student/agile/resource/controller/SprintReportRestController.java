package io.github.student.agile.resource.controller;

import io.github.student.agile.resource.dto.BurndownDTO;
import io.github.student.agile.resource.dto.BurnupDTO;
import io.github.student.agile.resource.dto.SprintComparisonDTO;
import io.github.student.agile.resource.dto.SprintFilter;
import io.github.student.agile.resource.dto.SprintReportDTO;
import io.github.student.agile.resource.service.BurndownService;
import io.github.student.agile.resource.service.BurnupService;
import io.github.student.agile.resource.service.SprintComparisonService;
import io.github.student.agile.resource.service.SprintCsvExportService;
import io.github.student.agile.resource.service.SprintReportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;

@RestController
@RequestMapping("/api/report")
@RequiredArgsConstructor
public class SprintReportRestController {

    private final SprintReportService sprintReportService;
    private final BurndownService burndownService;
    private final BurnupService burnupService;
    private final SprintComparisonService sprintComparisonService;
    private final SprintCsvExportService sprintCsvExportService;

    @GetMapping("/sprint/{sprintID}")
    public SprintReportDTO getSprintReport(@PathVariable("sprintID") Integer sprintID) {
        return sprintReportService.getSprintReport(sprintID);
    }

    @GetMapping("/sprint/{sprintID}/burndown")
    public BurndownDTO getBurndown(@PathVariable("sprintID") Integer sprintID) {
        return burndownService.getBurndown(sprintID);
    }

    @GetMapping("/sprint/{sprintID}/burnup")
    public BurnupDTO getBurnup(@PathVariable("sprintID") Integer sprintID) {
        return burnupService.getBurnup(sprintID);
    }

    private static final String SPRINT_FILTER_RULE = """
            Includes active and completed sprints of the project, ordered by actual start time \
            and then by sprint ID. With `from` and/or `to`, a sprint is included when its period \
            [startedAt, endedAt] overlaps the given range. Both bounds are inclusive UTC calendar \
            days: `from` starts at 00:00 UTC, `to` ends at 23:59:59.999999999 UTC. A missing bound \
            leaves that side open. An active sprint lasts until now. Sprints without a recorded \
            start are listed only when no bound is given.

            Errors: 400 for a date not in the YYYY-MM-DD format or `from` later than `to`, \
            403 for a user outside the project, 404 for a missing project.""";
    private static final String FROM_DESCRIPTION = "First included UTC day (YYYY-MM-DD). Optional.";
    private static final String TO_DESCRIPTION = "Last included UTC day (YYYY-MM-DD). Optional.";
    private static final MediaType TEXT_CSV_UTF8 = new MediaType("text", "csv", StandardCharsets.UTF_8);

    @Operation(summary = "Compare started sprints of a project", description = SPRINT_FILTER_RULE)
    @GetMapping("/project/{projectID}/sprints")
    public SprintComparisonDTO getSprintComparison(
            @PathVariable("projectID") Integer projectID,
            @Parameter(description = FROM_DESCRIPTION, example = "2026-11-01",
                    schema = @Schema(type = "string", format = "date"))
            @RequestParam(name = "from", required = false) String from,
            @Parameter(description = TO_DESCRIPTION, example = "2026-11-30",
                    schema = @Schema(type = "string", format = "date"))
            @RequestParam(name = "to", required = false) String to) {
        return sprintComparisonService.compare(projectID, SprintFilter.of(from, to));
    }

    @Operation(summary = "Export the sprint comparison of a project as CSV",
            description = """
                    UTF-8 CSV (RFC 4180, comma separator, CRLF line ends, no BOM) with the header \
                    projectID,sprintID,sprintName,startedAt,endedAt,completedIssueCount,\
                    uncompletedIssueCount,velocity. Dates are ISO-8601 UTC; a missing value is an empty \
                    field. An empty comparison gives only the header. Same sprints and filter as \
                    GET /api/report/project/{projectID}/sprints.

                    """ + SPRINT_FILTER_RULE)
    @GetMapping("/project/{projectID}/sprints/export")
    public ResponseEntity<byte[]> exportSprintComparison(
            @PathVariable("projectID") Integer projectID,
            @Parameter(description = FROM_DESCRIPTION, example = "2026-11-01",
                    schema = @Schema(type = "string", format = "date"))
            @RequestParam(name = "from", required = false) String from,
            @Parameter(description = TO_DESCRIPTION, example = "2026-11-30",
                    schema = @Schema(type = "string", format = "date"))
            @RequestParam(name = "to", required = false) String to) {
        byte[] csv = sprintCsvExportService.export(projectID, SprintFilter.of(from, to));
        return ResponseEntity.ok()
                .contentType(TEXT_CSV_UTF8)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename("sprints-project-" + projectID + ".csv").build().toString())
                .body(csv);
    }
}
