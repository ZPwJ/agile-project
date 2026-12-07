package io.github.student.agile.resource.controller;

import io.github.student.agile.resource.dto.analytics.BurndownChartDTO;
import io.github.student.agile.resource.dto.analytics.BurnupChartDTO;
import io.github.student.agile.resource.service.SprintAnalyticsService;
import io.swagger.v3.oas.annotations.Operation;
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

    private final SprintAnalyticsService sprintAnalyticsService;

    @Operation(summary = "Gets burndown chart data for a given sprint")
    @GetMapping("/{sprintId}/burndown")
    public ResponseEntity<BurndownChartDTO> getBurndownChart(@PathVariable Integer sprintId) {
        return ResponseEntity.ok(sprintAnalyticsService.getBurndownChart(sprintId));
    }
    @Operation(summary = "Gets burnup chart data for a given sprint")
    @GetMapping("/{sprintId}/burnup")
    public ResponseEntity<BurnupChartDTO> getBurnupChart(@PathVariable Integer sprintId) {
        return ResponseEntity.ok(sprintAnalyticsService.getBurnupChart(sprintId));
    }
}