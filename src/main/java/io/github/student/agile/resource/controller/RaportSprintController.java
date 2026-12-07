package io.github.student.agile.resource.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.github.student.agile.resource.dto.SprintRaportDTO;
import io.github.student.agile.resource.service.RaportSprintService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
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
            description = "Returns project sprints ordered by start date ascending, with sprints without a start date last and sprint ID as a tie-breaker. Optional startDateFrom and startDateTo filters inclusively match the sprint start date in UTC; they do not select sprints merely overlapping the range. Velocity is the sum of estimates of completed issues."
    )
    @ApiResponse(responseCode = "404", description = "Project not found")
    @ApiResponse(responseCode = "400", description = "Invalid project ID or start date range")
    @GetMapping("/project/{projectId}/sprints")
    public ResponseEntity<List<SprintRaportDTO>> getProjectSprintRaport(
            @PathVariable Integer projectId,
            @RequestParam(required = false) LocalDate startDateFrom,
            @RequestParam(required = false) LocalDate startDateTo
    ) {
        return ResponseEntity.ok(raportSprintService.getProjectRaport(projectId, startDateFrom, startDateTo));
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ProblemDetail> handleReportRequestError(ResponseStatusException exception) {
        HttpStatusCode status = exception.getStatusCode();
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, exception.getReason());
        return ResponseEntity.status(status).body(problem);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ProblemDetail> handleInvalidReportParameter(MethodArgumentTypeMismatchException exception) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST,
                "Invalid value for parameter '" + exception.getName() + "'"
        );
        return ResponseEntity.badRequest().body(problem);
    }

}
