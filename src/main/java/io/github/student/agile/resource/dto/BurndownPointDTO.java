package io.github.student.agile.resource.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;

@Schema(description = "A snapshot of remaining work")
public record BurndownPointDTO(
        @Schema(description = "UTC instant represented by this snapshot")
        Instant timestamp,
        @Schema(description = "Scope minus completed work, in story points")
        Long remainingPoints) {
}
