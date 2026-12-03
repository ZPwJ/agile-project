package io.github.student.agile.analytics.controller;

import io.github.student.agile.analytics.dto.BurndownDTO;
import io.github.student.agile.analytics.dto.BurnupDTO;
import io.github.student.agile.analytics.dto.SprintReportDTO;
import io.github.student.agile.analytics.service.SprintChartService;
import io.github.student.agile.analytics.service.SprintReportService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/sprint/{sprintId}")
@RequiredArgsConstructor
public class SprintAnalyticsRestController {

    private final SprintReportService sprintReportService;
    private final SprintChartService sprintChartService;

    @GetMapping("/report")
    public ResponseEntity<SprintReportDTO> getReport(@PathVariable Integer sprintId) {
        return ResponseEntity.ok(sprintReportService.getReport(sprintId));
    }

    @GetMapping("/burndown")
    public ResponseEntity<BurndownDTO> getBurndown(@PathVariable Integer sprintId) {
        return ResponseEntity.ok(sprintChartService.getBurndown(sprintId));
    }

    @GetMapping("/burnup")
    public ResponseEntity<BurnupDTO> getBurnup(@PathVariable Integer sprintId) {
        return ResponseEntity.ok(sprintChartService.getBurnup(sprintId));
    }
}
