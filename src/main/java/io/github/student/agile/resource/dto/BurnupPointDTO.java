package io.github.student.agile.resource.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;

@Schema(description = "A snapshot of completed work and scope")
public record BurnupPointDTO(
        @Schema(description = "UTC instant represented by this snapshot")
        Instant timestamp,
        @Schema(description = "Story points completed within the scope at this instant")
        Long completedPoints,
        @Schema(description = "Total story points in scope at this instant")
        Long scopePoints) {
}
