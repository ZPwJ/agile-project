package io.github.student.agile.resource.controller;


import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.PathVariable;

@RestController
@RequestMapping("/api/analytics")
@RequiredArgsConstructor
public class ChartController {


    @GetMapping("/burndown/sprint/{sprintId}")
    public void burndownChart(@PathVariable Integer sprintId) {

    }
}
