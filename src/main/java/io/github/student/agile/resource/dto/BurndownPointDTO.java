package io.github.student.agile.resource.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;

public record BurndownPointDTO(
        @Schema(description = "Sprint day (UTC, ISO-8601 yyyy-MM-dd). The value describes the state at the end of this day.", example = "2026-01-05")
        LocalDate date,
        @Schema(description = "Work remaining at the end of the day, in the chart unit. Never negative.", example = "13")
        int remaining) {
}
