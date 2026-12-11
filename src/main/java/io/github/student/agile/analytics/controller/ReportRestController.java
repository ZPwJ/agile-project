
package io.github.student.agile.analytics.controller;

import io.github.student.agile.analytics.dto.SprintReportDTO;
import io.github.student.agile.analytics.service.ReportService;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.ContentDisposition;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/reports")
@RequiredArgsConstructor
@Validated
public class ReportRestController {

    private final ReportService reportService;

    @GetMapping("/sprints")
    public List<SprintReportDTO> getSprintReports(
            @RequestParam Integer projectId,
            @RequestParam
            @NotNull
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate from,
            @RequestParam
            @NotNull
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate to
    ) {
        validateProjectId(projectId);

        return reportService.getSprintReports(projectId, from, to);
    }

    @GetMapping(value = "/sprints/csv", produces = "text/csv")
    public ResponseEntity<byte[]> exportSprintReportsToCsv(
            @RequestParam Integer projectId,
            @RequestParam
            @NotNull
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate from,
            @RequestParam
            @NotNull
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate to
    ) {
        validateProjectId(projectId);

        List<SprintReportDTO> reports =
                reportService.getSprintReports(projectId, from, to);

        String csv = generateCsv(reports);

        // BOM ensures correct UTF-8 recognition in spreadsheet programs.
        byte[] csvBytes = ("\uFEFF" + csv)
                .getBytes(StandardCharsets.UTF_8);

        HttpHeaders headers = new HttpHeaders();

        headers.setContentType(
                MediaType.parseMediaType("text/csv;charset=UTF-8")
        );

        headers.setContentDisposition(
                ContentDisposition.attachment()
                        .filename("sprint-report.csv")
                        .build()
        );

        headers.setContentLength(csvBytes.length);

        return new ResponseEntity<>(
                csvBytes,
                headers,
                HttpStatus.OK
        );
    }

    private void validateProjectId(Integer projectId) {
        if (projectId == null || projectId <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Project ID must be a positive number"
            );
        }
    }

    private String generateCsv(List<SprintReportDTO> reports) {
        StringBuilder csv = new StringBuilder();

        csv.append("projectId,sprintId,sprintName,startDate,endDate,")
                .append("completedTasks,incompleteTasks,velocity")
                .append("\r\n");

        for (SprintReportDTO report : reports) {
            csv.append(report.getProjectId()).append(",");
            csv.append(report.getSprintId()).append(",");
            csv.append(escapeCsv(report.getSprintName())).append(",");
            csv.append(report.getStartDate()).append(",");
            csv.append(report.getEndDate() == null
                    ? ""
                    : report.getEndDate()).append(",");
            csv.append(report.getCompletedTasks()).append(",");
            csv.append(report.getIncompleteTasks()).append(",");
            csv.append(report.getVelocity());
            csv.append("\r\n");
        }

        return csv.toString();
    }

    private String escapeCsv(String value) {
        if (value == null) {
            return "";
        }

        if (value.contains(",")
                || value.contains("\"")
                || value.contains("\n")
                || value.contains("\r")) {

            return "\"" + value.replace("\"", "\"\"") + "\"";
        }

        return value;
    }
}
