package io.github.student.agile.resource.dto.analytics;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;

public record BurnupPointDTO(
        LocalDate date,
        @Schema(
                description = "Łączna liczba ukończonych story points (SP) do danego dnia.",
                example = "13"
        )
        Integer completed,
        @Schema(
                description = "Całkowity zakres sprintu w danym dniu, wyrażony w story points (SP).",
                example = "42"
        )
        Integer totalScope
) {
}