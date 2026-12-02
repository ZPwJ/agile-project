package io.github.student.agile.resource.controller;

import io.github.student.agile.resource.dto.BurndownDTO;
import io.github.student.agile.resource.dto.SprintReportDTO;
import io.github.student.agile.resource.service.SprintAnalyticsService;
import io.swagger.v3.oas.annotations.Operation;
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

    @Operation(summary = "Sprint summary report",
            description = "Initial issue count, done / not done issues, velocity and remaining estimation of a sprint, "
                    + "computed from issue history at the sprint start and close. Unknown sprint returns 404.")
    @GetMapping("/sprints/{sprintId}/report")
    public ResponseEntity<SprintReportDTO> getSprintReport(@PathVariable Integer sprintId) {
        return ResponseEntity.ok(sprintAnalyticsService.getSprintReport(sprintId));
    }

    @Operation(summary = "Sprint burndown data",
            description = "One point per sprint day: remaining story points (estimations of issues in the sprint "
                    + "that are not DONE), computed from issue history. Unknown sprint returns 404.")
    @GetMapping("/sprints/{sprintId}/burndown")
    public ResponseEntity<BurndownDTO> getSprintBurndown(@PathVariable Integer sprintId) {
        return ResponseEntity.ok(sprintAnalyticsService.getSprintBurndown(sprintId));
    }
}