package io.github.student.agile.resource.controller;

import io.github.student.agile.exception.ApiErrorResponse;
import io.github.student.agile.resource.dto.ProjectSprintComparisonDTO;
import io.github.student.agile.resource.service.SprintComparisonService;
import io.github.student.agile.resource.service.csv.SprintComparisonCsvExporter;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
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
import java.time.LocalDate;

@RestController
@RequestMapping("/api/analytics/projects")
@RequiredArgsConstructor
@Tag(name = "Sprint Analytics", description = "Sprint analytics and project sprint comparison endpoints")
public class SprintComparisonExportRestController {

    static final MediaType TEXT_CSV_UTF8 = new MediaType("text", "csv", StandardCharsets.UTF_8);

    private final SprintComparisonService sprintComparisonService;
    private final SprintComparisonCsvExporter csvExporter;

    @Operation(
            summary = "Export project sprint comparison to CSV",
            description = "Returns the same sprints as the comparison endpoint (same filters and order) as a CSV file: "
                    + "RFC 4180, UTF-8 with BOM, comma separator, CRLF line endings, header row always present. "
                    + "Dates are ISO-8601 in UTC. An empty comparison produces a file with the header only."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "CSV file",
                    content = @Content(mediaType = "text/csv", schema = @Schema(type = "string", format = "binary"))
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid date range (from > to) or invalid parameter format",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class))
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Project with the given ID was not found",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class))
            ),
            @ApiResponse(
                    responseCode = "409",
                    description = "Completed sprint is missing its saved snapshot",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class))
            )
    })
    @GetMapping("/{projectId}/sprints/comparison/export")
    public ResponseEntity<byte[]> exportProjectSprintComparison(
            @Parameter(description = "Project identifier", example = "1")
            @PathVariable Integer projectId,
            @Parameter(description = "Inclusive range start date in ISO-8601 format (UTC)", example = "2026-12-01")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @Parameter(description = "Inclusive range end date in ISO-8601 format (UTC)", example = "2026-12-31")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to
    ) {
        ProjectSprintComparisonDTO comparison = sprintComparisonService.compareProjectSprints(projectId, from, to);

        ContentDisposition attachment = ContentDisposition.attachment()
                .filename(csvExporter.buildFileName(comparison))
                .build();

        return ResponseEntity.ok()
                .contentType(TEXT_CSV_UTF8)
                .header(HttpHeaders.CONTENT_DISPOSITION, attachment.toString())
                .body(csvExporter.exportAsUtf8Bytes(comparison));
    }
}