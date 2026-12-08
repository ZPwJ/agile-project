package io.github.student.agile.analytics.dto;

import java.time.LocalDate;

public record BurnupPointDTO(
        int day,
        LocalDate date,
        int completedWork,
        int totalScope
) {}
