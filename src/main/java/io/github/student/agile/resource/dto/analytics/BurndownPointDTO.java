package io.github.student.agile.resource.dto.analytics;

import java.time.LocalDate;

public record BurndownPointDTO(
        LocalDate date,
        int remainingWork
) {}