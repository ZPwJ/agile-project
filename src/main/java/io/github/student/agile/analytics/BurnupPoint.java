package io.github.student.agile.analytics;

import java.util.Date;

public record BurnupPoint(
        Date date,
        int completedWork,
        int totalScope,
        EstimationUnit unit) {
}
