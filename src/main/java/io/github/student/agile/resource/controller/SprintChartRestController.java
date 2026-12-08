package io.github.student.agile.resource.controller;

import io.github.student.agile.resource.dto.BurndownChartDTO;
import io.github.student.agile.resource.dto.BurnupChartDTO;
import io.github.student.agile.resource.service.SprintChartService;
import io.swagger.v3.oas.annotations.Operation;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/sprints")
@RequiredArgsConstructor
public class SprintChartRestController {

    private final SprintChartService sprintChartService;

    @Operation(summary = "Burndown chart data", description = "Remaining work at the end of each sprint day, calculated from the sprint issue event log.")
    @GetMapping("/{id}/burndown")
    public ResponseEntity<BurndownChartDTO> getBurndownChart(@PathVariable Integer id) {
        return ResponseEntity.ok(sprintChartService.getBurndownChart(id));
    }

    @Operation(summary = "Burnup chart data", description = "Cumulative completed work and total scope at the end of each sprint day, calculated from the sprint issue event log.")
    @GetMapping("/{id}/burnup")
    public ResponseEntity<BurnupChartDTO> getBurnupChart(@PathVariable Integer id) {
        return ResponseEntity.ok(sprintChartService.getBurnupChart(id));
    }
}
