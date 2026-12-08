package io.github.student.agile.resource.controller;

import io.github.student.agile.resource.dto.SprintSummaryDTO;
import io.github.student.agile.resource.service.SprintSummaryService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/projects")
@RequiredArgsConstructor
public class ProjectSprintSummaryRestController {

    private final SprintSummaryService sprintSummaryService;

    @GetMapping("/{id}/sprints/summary")
    public ResponseEntity<List<SprintSummaryDTO>> getProjectSprintsSummary(@PathVariable Integer id) {
        return ResponseEntity.ok(sprintSummaryService.getProjectSprintsSummary(id));
    }
}
