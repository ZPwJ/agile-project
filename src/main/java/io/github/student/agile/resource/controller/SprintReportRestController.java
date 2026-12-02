package io.github.student.agile.resource.controller;

import io.github.student.agile.exception.handler.ApiError;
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
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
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
@Tag(name = "Sprint analytics")
@ApiResponse(responseCode = "401", description = "Missing or invalid bearer token", content = @Content)
@ApiResponse(responseCode = "403", description = "User is outside the project",
        content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                schema = @Schema(implementation = ApiError.class)))
@ApiResponse(responseCode = "404", description = "Sprint or project does not exist",
        content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                schema = @Schema(implementation = ApiError.class)))
public class SprintReportRestController {

    private static final String SPRINT_ID_DESCRIPTION = "Identifier of a started sprint";
    private static final String PROJECT_ID_DESCRIPTION = "Identifier of the project";

    private final SprintReportService sprintReportService;
    private final BurndownService burndownService;
    private final BurnupService burnupService;
    private final SprintComparisonService sprintComparisonService;
    private final SprintCsvExportService sprintCsvExportService;

    @Operation(summary = "Get a sprint report",
            description = """
                    Counts and story points derived from the event log.
                    Tasks without estimates count as zero points.
                    Metrics that cannot be reconstructed are null.
                    """)
    @ApiResponse(responseCode = "200", description = "Sprint report",
            content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = SprintReportDTO.class)))
    @ApiResponse(responseCode = "400", description = "Invalid sprint identifier",
            content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "409", description = "Sprint has not started",
            content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ApiError.class)))
    @GetMapping("/sprint/{sprintID}")
    public SprintReportDTO getSprintReport(@Parameter(description = SPRINT_ID_DESCRIPTION) @PathVariable("sprintID") Integer sprintID) {
        return sprintReportService.getSprintReport(sprintID);
    }

    @Operation(summary = "Get sprint burndown",
            description = """
                    Remaining story points at the start, at UTC day boundaries and at the final cutoff.
                    An unavailable history produces an empty series.
                    """)
    @ApiResponse(responseCode = "200", description = "Sprint burndown data",
            content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = BurndownDTO.class)))
    @ApiResponse(responseCode = "400", description = "Invalid sprint identifier",
            content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "409", description = "Sprint has not started",
            content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ApiError.class)))
    @GetMapping("/sprint/{sprintID}/burndown")
    public BurndownDTO getBurndown(@Parameter(description = SPRINT_ID_DESCRIPTION) @PathVariable("sprintID") Integer sprintID) {
        return burndownService.getBurndown(sprintID);
    }

    @Operation(summary = "Get sprint burnup",
            description = """
                    Completed and total story points at the start, at UTC day boundaries and at the final cutoff.
                    An unavailable history produces an empty series.
                    """)
    @ApiResponse(responseCode = "200", description = "Sprint burnup data",
            content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = BurnupDTO.class)))
    @ApiResponse(responseCode = "400", description = "Invalid sprint identifier",
            content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "409", description = "Sprint has not started",
            content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ApiError.class)))
    @GetMapping("/sprint/{sprintID}/burnup")
    public BurnupDTO getBurnup(@Parameter(description = SPRINT_ID_DESCRIPTION) @PathVariable("sprintID") Integer sprintID) {
        return burnupService.getBurnup(sprintID);
    }

    private static final String SPRINT_FILTER_RULE = """
            Includes active and completed sprints of the project, ordered by actual start time \
            and then by sprint ID. With `from` and/or `to`, a sprint is included when its period \
            [startedAt, endedAt] overlaps the given range. Both bounds are inclusive UTC calendar \
            days: `from` starts at 00:00 UTC, `to` ends at 23:59:59.999999999 UTC. A missing bound \
            leaves that side open. An active sprint lasts until now. Sprints without a recorded \
            start are listed only when no bound is given.""";
    private static final String INVALID_COMPARISON_REQUEST =
            "Invalid project identifier or date, or from is later than to";
    private static final String FROM_DESCRIPTION = "First included UTC day (YYYY-MM-DD). Optional.";
    private static final String TO_DESCRIPTION = "Last included UTC day (YYYY-MM-DD). Optional.";
    private static final MediaType TEXT_CSV_UTF8 = new MediaType("text", "csv", StandardCharsets.UTF_8);

    @Operation(summary = "Compare started sprints of a project", description = SPRINT_FILTER_RULE)
    @ApiResponse(responseCode = "200", description = "Sprint comparison, possibly empty",
            content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = SprintComparisonDTO.class)))
    @ApiResponse(responseCode = "400", description = INVALID_COMPARISON_REQUEST,
            content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ApiError.class)))
    @GetMapping("/project/{projectID}/sprints")
    public SprintComparisonDTO getSprintComparison(
            @Parameter(description = PROJECT_ID_DESCRIPTION) @PathVariable("projectID") Integer projectID,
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
                    GET /api/report/project/{projectID}/sprints. Request errors include a JSON body.

                    """ + SPRINT_FILTER_RULE)
    @ApiResponse(responseCode = "200", description = "CSV attachment",
            content = @Content(mediaType = "text/csv", schema = @Schema(type = "string", format = "binary")),
            headers = @Header(name = HttpHeaders.CONTENT_DISPOSITION,
                    description = "Attachment named sprints-project-{projectID}.csv",
                    schema = @Schema(type = "string")))
    @ApiResponse(responseCode = "400", description = INVALID_COMPARISON_REQUEST,
            content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ApiError.class)))
    @GetMapping("/project/{projectID}/sprints/export")
    public ResponseEntity<byte[]> exportSprintComparison(
            @Parameter(description = PROJECT_ID_DESCRIPTION) @PathVariable("projectID") Integer projectID,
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
