package io.github.student.agile.analytics.dto;

import java.time.LocalDate;
import java.util.List;

public record BurnupDTO(
        Integer sprintId,
        String estimationUnit,
        LocalDate startDate,
        LocalDate endDate,
        boolean scopeHistoryAvailable,
        List<BurnupPointDTO> points
) {}
