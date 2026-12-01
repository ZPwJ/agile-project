package io.github.student.agile.resource.controller;

import io.github.student.agile.resource.dto.SprintReportDTO;
import io.github.student.agile.resource.service.SprintAnalyticsService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/analytics")
@RequiredArgsConstructor
public class SprintAnalyticsRestController {
    private final SprintAnalyticsService sprintAnalyticsService;

    @GetMapping("/sprints/{sprintId}/report")
    public ResponseEntity<SprintReportDTO> getSprintReport(@PathVariable Integer sprintId) {
        return ResponseEntity.ok(sprintAnalyticsService.getSprintReport(sprintId));
    }
}
