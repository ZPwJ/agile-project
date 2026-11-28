package io.github.student.agile.resource.controller;


import io.github.student.agile.resource.dto.BurndownDTO;
import io.github.student.agile.resource.service.BurndownService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.PathVariable;

@RestController
@RequestMapping("/api/analytics")
@RequiredArgsConstructor
public class ChartController {

    private final BurndownService burndownService;

    @GetMapping("/burndown/sprint/{sprintId}")
    public BurndownDTO burndownChart(@PathVariable Integer sprintId) {
        return burndownService.getBurndown(sprintId);
    }
}
