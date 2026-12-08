package io.github.student.agile.resource.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;

public record BurnupPointDTO(
        @Schema(description = "Sprint day (UTC, ISO-8601 yyyy-MM-dd). The values describe the state at the end of this day.", example = "2026-01-05")
        LocalDate date,
        @Schema(description = "Cumulative estimation of issues completed in this sprint up to the end of the day, in the chart unit.", example = "8")
        int completed,
        @Schema(description = "Total sprint scope at the end of the day: scope at start plus added minus removed issues, in the chart unit.", example = "21")
        int totalScope) {
}
