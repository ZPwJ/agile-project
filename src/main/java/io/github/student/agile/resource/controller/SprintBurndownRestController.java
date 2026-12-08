package io.github.student.agile.resource.controller;

import io.github.student.agile.resource.dto.SprintBurndownDTO;
import io.github.student.agile.resource.service.SprintBurndownService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/analytics/sprints")
@RequiredArgsConstructor
public class SprintBurndownRestController {

    private final SprintBurndownService sprintBurndownService;

    @GetMapping("/{sprintId}/burndown")
    public ResponseEntity<SprintBurndownDTO> getSprintBurndown(@PathVariable Integer sprintId) {
        return ResponseEntity.ok(sprintBurndownService.getSprintBurndown(sprintId));
    }
}
