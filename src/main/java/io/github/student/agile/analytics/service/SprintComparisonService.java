package io.github.student.agile.analytics.service;

import io.github.student.agile.analytics.dto.SprintComparisonDTO;
import java.time.LocalDate;

public interface SprintComparisonService {

    SprintComparisonDTO compare(Integer projectId, LocalDate from, LocalDate to);
}
