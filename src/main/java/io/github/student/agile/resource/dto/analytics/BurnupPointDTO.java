package io.github.student.agile.resource.dto.analytics;

import java.time.LocalDate;

public record BurnupPointDTO(
        LocalDate date,
        Integer completed,
        Integer totalScope
) {
}