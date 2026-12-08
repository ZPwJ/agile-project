package io.github.student.agile.resource.controller;

import io.github.student.agile.resource.dto.SprintReportDTO;
import io.github.student.agile.resource.service.SprintMetricsService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/sprints")
@RequiredArgsConstructor
public class SprintReportRestController {

    private final SprintMetricsService sprintMetricsService;

    @GetMapping("/{id}/report")
    public ResponseEntity<SprintReportDTO> getSprintReport(@PathVariable Integer id) {
        return ResponseEntity.ok(sprintMetricsService.getSprintReport(id));
    }
}
