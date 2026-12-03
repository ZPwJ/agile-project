package io.github.student.agile.resource.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.github.student.agile.resource.dto.SprintRaportDTO;
import io.github.student.agile.resource.service.RaportSprintService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/analytics")
@RequiredArgsConstructor
public class RaportSprintController {

    private final RaportSprintService raportSprintService;


    @GetMapping("/sprint/raport/{sprintId}")
    public ResponseEntity<SprintRaportDTO> getSprintRaport(@PathVariable Integer sprintId) {
        SprintRaportDTO raportSprintDTO = raportSprintService.getRaport(sprintId);

        return ResponseEntity.ok(raportSprintDTO);
    }

    @Operation(
            summary = "Get sprint report for a project",
            description = "Returns all project sprints ordered by start date ascending, with sprints without a start date last and sprint ID as a tie-breaker. Velocity is the sum of estimates of completed issues."
    )
    @ApiResponse(responseCode = "404", description = "Project not found")
    @GetMapping("/project/{projectId}/sprints")
    public ResponseEntity<List<SprintRaportDTO>> getProjectSprintRaport(@PathVariable Integer projectId) {
        return ResponseEntity.ok(raportSprintService.getProjectRaport(projectId));
    }

}
