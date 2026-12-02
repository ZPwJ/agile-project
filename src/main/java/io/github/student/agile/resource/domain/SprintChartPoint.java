package io.github.student.agile.resource.domain;

import java.time.LocalDate;

public record SprintChartPoint(LocalDate date, int totalScope, int completed) {

    public int remaining() {
        return Math.max(0, totalScope - completed);
    }
}
