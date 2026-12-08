package io.github.student.agile.resource.controller;

import io.github.student.agile.resource.service.SprintSummaryCsvService;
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
import java.time.ZonedDateTime;

import static org.springframework.format.annotation.DateTimeFormat.ISO.DATE_TIME;

@RestController
@RequestMapping("/api/projects")
@RequiredArgsConstructor
public class ProjectSprintSummaryCsvRestController {

    private static final MediaType TEXT_CSV_UTF8 = new MediaType("text", "csv", StandardCharsets.UTF_8);

    private final SprintSummaryCsvService sprintSummaryCsvService;

    @GetMapping("/{id}/sprints/summary.csv")
    public ResponseEntity<String> getProjectSprintsSummaryCsv(
            @PathVariable Integer id,
            @RequestParam(required = false) @DateTimeFormat(iso = DATE_TIME) ZonedDateTime from,
            @RequestParam(required = false) @DateTimeFormat(iso = DATE_TIME) ZonedDateTime to) {
        String csv = sprintSummaryCsvService.exportProjectSprintsSummary(id, from, to);
        return ResponseEntity.ok()
                .contentType(TEXT_CSV_UTF8)
                .header(HttpHeaders.CONTENT_DISPOSITION, attachmentNamed(id))
                .body(csv);
    }

    private static String attachmentNamed(Integer projectID) {
        return ContentDisposition.attachment()
                .filename("sprint-summary-project-" + projectID + ".csv")
                .build()
                .toString();
    }
}
