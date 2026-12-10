package io.github.student.agile.analytics.service;

import java.time.LocalDate;

public interface SprintComparisonCsvService {

    String export(Integer projectId, LocalDate from, LocalDate to);
}
