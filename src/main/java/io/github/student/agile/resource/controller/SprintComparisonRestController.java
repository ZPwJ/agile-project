package io.github.student.agile.resource.controller;

import io.github.student.agile.resource.analytics.SprintComparisonCsvFile;
import io.github.student.agile.resource.analytics.SprintComparisonExportService;
import io.github.student.agile.resource.analytics.SprintComparisonService;
import io.github.student.agile.resource.dto.analytics.SprintComparisonRowDTO;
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
import java.util.List;

/**
 * Project sprint comparison endpoints, see {@code docs/sprint-analytics.md}.
 */
@RestController
@RequestMapping("/api/analytics")
@RequiredArgsConstructor
public class SprintComparisonRestController {

    static final MediaType TEXT_CSV = new MediaType("text", "csv", StandardCharsets.UTF_8);

    private final SprintComparisonService sprintComparisonService;
    private final SprintComparisonExportService sprintComparisonExportService;

    /**
     * Comparison of the started sprints of a project, oldest sprint first (WF-5), optionally only the sprints
     * overlapping the {@code from}–{@code to} range (WF-6): optional ISO-8601 dates ({@code yyyy-MM-dd}), both inclusive.
     * A non-numeric id, an invalid date or {@code from} after {@code to} returns 400, an unknown project 404.
     */
    @GetMapping("/projects/{projectId}/sprints")
    public ResponseEntity<List<SprintComparisonRowDTO>> getProjectSprints(
            @PathVariable Integer projectId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ResponseEntity.ok(sprintComparisonService.getProjectSprints(projectId, from, to));
    }

    /**
     * The same comparison as a CSV file to download (WF-7), format in docs/sprint-analytics.md (5.3).
     * {@code from} and {@code to} are optional ISO-8601 dates ({@code yyyy-MM-dd}) with the same rules as the comparison.
     * Errors (400, 404) are returned as JSON, like in other endpoints.
     */
    @GetMapping("/projects/{projectId}/sprints/export.csv")
    public ResponseEntity<byte[]> exportProjectSprints(
            @PathVariable Integer projectId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        SprintComparisonCsvFile file = sprintComparisonExportService.exportProjectSprints(projectId, from, to);
        return ResponseEntity.ok()
                .contentType(TEXT_CSV)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(file.getFileName()).build().toString())
                .body(file.getContent());
    }
}
