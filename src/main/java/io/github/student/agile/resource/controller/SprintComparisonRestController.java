package io.github.student.agile.resource.controller;

import io.github.student.agile.resource.analytics.SprintComparisonService;
import io.github.student.agile.resource.dto.analytics.SprintComparisonRowDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Project sprint comparison endpoints, see {@code docs/sprint-analytics.md}.
 */
@RestController
@RequestMapping("/api/analytics")
@RequiredArgsConstructor
public class SprintComparisonRestController {

    private final SprintComparisonService sprintComparisonService;

    /**
     * Comparison of all sprints of a project, oldest sprint first (WF-5).
     * A non-numeric id returns 400, an unknown project 404.
     */
    @GetMapping("/projects/{projectId}/sprints")
    public ResponseEntity<List<SprintComparisonRowDTO>> getProjectSprints(@PathVariable Integer projectId) {
        return ResponseEntity.ok(sprintComparisonService.getProjectSprints(projectId, null, null));
    }
}
