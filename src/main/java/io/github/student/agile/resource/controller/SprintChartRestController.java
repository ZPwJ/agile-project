package io.github.student.agile.resource.controller;

import io.github.student.agile.resource.analytics.SprintChartService;
import io.github.student.agile.resource.dto.analytics.BurndownPointDTO;
import io.github.student.agile.resource.dto.analytics.BurnupPointDTO;
import io.github.student.agile.resource.dto.analytics.SprintChartDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Burndown and burnup chart data endpoints, see {@code docs/sprint-analytics.md}.
 */
@RestController
@RequestMapping("/api/analytics")
@RequiredArgsConstructor
public class SprintChartRestController {

    private final SprintChartService sprintChartService;

    /** Burnup chart data of a sprint (WF-4). A non-numeric id returns 400, an unknown sprint 404. */
    @GetMapping("/sprints/{sprintId}/burnup")
    public ResponseEntity<SprintChartDTO<BurnupPointDTO>> getBurnup(@PathVariable Integer sprintId) {
        return ResponseEntity.ok(sprintChartService.getBurnup(sprintId));
    }

    /** Burndown chart data of a sprint (WF-3). A non-numeric id returns 400, an unknown sprint 404. */
    @GetMapping("/sprints/{sprintId}/burndown")
    public ResponseEntity<SprintChartDTO<BurndownPointDTO>> getBurndown(@PathVariable Integer sprintId) {
        return ResponseEntity.ok(sprintChartService.getBurndown(sprintId));
    }
}
