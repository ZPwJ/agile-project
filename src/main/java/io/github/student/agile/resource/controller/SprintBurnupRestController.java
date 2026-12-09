package io.github.student.agile.resource.controller;

import io.github.student.agile.resource.dto.SprintBurnupDTO;
import io.github.student.agile.resource.service.SprintBurnupService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/analytics/sprints")
@RequiredArgsConstructor
public class SprintBurnupRestController {

    private final SprintBurnupService sprintBurnupService;

    @GetMapping("/{sprintId}/burnup")
    public ResponseEntity<SprintBurnupDTO> getSprintBurnup(@PathVariable Integer sprintId) {
        return ResponseEntity.ok(sprintBurnupService.getSprintBurnup(sprintId));
    }
}