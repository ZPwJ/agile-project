package io.github.student.agile.resource.controller;

import io.github.student.agile.resource.dto.SprintSummaryDTO;
import io.github.student.agile.resource.service.SprintSummaryService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/analytics/sprints")
@RequiredArgsConstructor
public class SprintAnalyticsRestController {

    private final SprintSummaryService sprintSummaryService;

    @GetMapping("/{sprintId}/summary")
    public ResponseEntity<SprintSummaryDTO> getSprintSummary(@PathVariable Integer sprintId) {
        return ResponseEntity.ok(sprintSummaryService.getSprintSummary(sprintId));
    }
}

