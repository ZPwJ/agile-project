package io.github.student.agile.resource.controller;

import io.github.student.agile.exception.definition.NotFoundException;
import io.github.student.agile.resource.dto.SingleSprintReportDTO;
import io.github.student.agile.resource.service.SingleReportService;
import io.github.student.agile.resource.service.VelocityService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import static io.github.student.agile.exception.dictionary.ExceptionMessages.SPRINT_DOES_NOT_EXISTS;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.SPRINT_NOT_STARTED;

@RestController
@RequestMapping("/api/report")
@RequiredArgsConstructor
public class ReportController {
    private final SingleReportService reportService;
    private final VelocityService velocityService;

    @Operation(summary = "Summary report of 1 sprint")
    @ApiResponses(value={
            @ApiResponse(responseCode="200", description = "Report generated"),
            @ApiResponse(responseCode="400", description = SPRINT_NOT_STARTED),
            @ApiResponse(responseCode="404", description = SPRINT_DOES_NOT_EXISTS)
    })
    @GetMapping("/{sprintID}")
    public ResponseEntity<SingleSprintReportDTO> getReport(@PathVariable Integer sprintID) {
        return ResponseEntity.ok(reportService.generateReport(sprintID));
    }
    @GetMapping("/velocity/{sprintID}")
    public ResponseEntity<Integer> getVelocity(@PathVariable Integer sprintID) {
        return ResponseEntity.ok(velocityService.calculateVelocity(sprintID));
    }
    @ExceptionHandler
    public ResponseEntity<String> handleException1(Exception ex) {
        if(ex.getClass()== NotFoundException.class) return ResponseEntity.status(404).body(ex.getMessage());
        else if(ex.getMessage().equals(SPRINT_NOT_STARTED)) return ResponseEntity.status(400).body(ex.getMessage());
        else return ResponseEntity.status(500).body(ex.getMessage());
    }
}
