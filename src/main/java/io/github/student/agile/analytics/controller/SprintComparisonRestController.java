package io.github.student.agile.analytics.controller;

import io.github.student.agile.analytics.dto.SprintComparisonDTO;
import io.github.student.agile.analytics.service.SprintComparisonCsvService;
import io.github.student.agile.analytics.service.SprintComparisonService;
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
@RequestMapping("/api/scrum-project/{projectId}/sprint-comparison")
@RequiredArgsConstructor
public class SprintComparisonRestController {

    private static final MediaType TEXT_CSV = new MediaType("text", "csv", StandardCharsets.UTF_8);

    private final SprintComparisonService sprintComparisonService;
    private final SprintComparisonCsvService sprintComparisonCsvService;

    @GetMapping
    public ResponseEntity<SprintComparisonDTO> getComparison(
            @PathVariable Integer projectId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ResponseEntity.ok(sprintComparisonService.compare(projectId, from, to));
    }

    @GetMapping(value = "/csv", produces = "text/csv")
    public ResponseEntity<String> exportComparison(
            @PathVariable Integer projectId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        String csv = sprintComparisonCsvService.export(projectId, from, to);
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename("sprint-comparison-project-" + projectId + ".csv")
                .build();
        return ResponseEntity.ok()
                .contentType(TEXT_CSV)
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .body(csv);
    }
}
