package io.github.student.agile.resource.controller;

import io.github.student.agile.resource.dto.BurndownDTO;
import io.github.student.agile.resource.dto.BurnupDTO;
import io.github.student.agile.resource.dto.SprintComparisonDTO;
import io.github.student.agile.resource.dto.SprintReportDTO;
import io.github.student.agile.resource.service.BurndownService;
import io.github.student.agile.resource.service.BurnupService;
import io.github.student.agile.resource.service.SprintComparisonService;
import io.github.student.agile.resource.service.SprintReportService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/report")
@RequiredArgsConstructor
public class SprintReportRestController {

    private final SprintReportService sprintReportService;
    private final BurndownService burndownService;
    private final BurnupService burnupService;
    private final SprintComparisonService sprintComparisonService;

    @GetMapping("/sprint/{sprintID}")
    public SprintReportDTO getSprintReport(@PathVariable("sprintID") Integer sprintID) {
        return sprintReportService.getSprintReport(sprintID);
    }

    @GetMapping("/sprint/{sprintID}/burndown")
    public BurndownDTO getBurndown(@PathVariable("sprintID") Integer sprintID) {
        return burndownService.getBurndown(sprintID);
    }

    @GetMapping("/sprint/{sprintID}/burnup")
    public BurnupDTO getBurnup(@PathVariable("sprintID") Integer sprintID) {
        return burnupService.getBurnup(sprintID);
    }

    @GetMapping("/project/{projectID}/sprints")
    public SprintComparisonDTO getSprintComparison(@PathVariable("projectID") Integer projectID) {
        return sprintComparisonService.compare(projectID);
    }
}
