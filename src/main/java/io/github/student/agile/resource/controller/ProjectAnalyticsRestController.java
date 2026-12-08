package io.github.student.agile.resource.controller;

import io.github.student.agile.exception.ApiErrorResponse;
import io.github.student.agile.resource.dto.ProjectSprintComparisonDTO;
import io.github.student.agile.resource.service.SprintComparisonService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/analytics/projects")
@RequiredArgsConstructor
@Tag(name = "Sprint Analytics", description = "Sprint analytics and project sprint comparison endpoints")
public class ProjectAnalyticsRestController {

    private final SprintComparisonService sprintComparisonService;

    @Operation(
            summary = "Compare sprints in a project",
            description = "Returns comparison metrics (completed issues, uncompleted issues, velocity) for all sprints in the specified project, sorted by startDate ASC and sprintId ASC, with optional ISO-8601 date range overlap filtering (UTC)."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Sprint comparison metrics returned successfully",
                    content = @Content(schema = @Schema(implementation = ProjectSprintComparisonDTO.class))
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid date range (from > to) or invalid parameter format",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Project with the given ID was not found",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))
            ),
            @ApiResponse(
                    responseCode = "409",
                    description = "Completed sprint is missing its saved snapshot",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))
            )
    })
    @GetMapping("/{projectId}/sprints/comparison")
    public ResponseEntity<ProjectSprintComparisonDTO> compareProjectSprints(
            @Parameter(description = "Project identifier", example = "1")
            @PathVariable Integer projectId,
            @Parameter(description = "Inclusive range start date in ISO-8601 format (UTC)", example = "2026-12-01")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @Parameter(description = "Inclusive range end date in ISO-8601 format (UTC)", example = "2026-12-31")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to
    ) {
        return ResponseEntity.ok(sprintComparisonService.compareProjectSprints(projectId, from, to));
    }
}