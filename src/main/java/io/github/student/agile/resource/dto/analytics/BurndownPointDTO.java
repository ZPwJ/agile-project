package io.github.student.agile.resource.dto.analytics;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;

public record BurndownPointDTO(
        LocalDate date,
        @Schema(
                description = "Pozostała praca w danym dniu, wyrażona w story points (SP).",
                example = "13"
        )
        int remainingWork
) {}