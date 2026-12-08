package io.github.student.agile.resource.service;

import io.github.student.agile.resource.dto.ProjectSprintComparisonDTO;

import java.time.LocalDate;

public interface SprintComparisonService {

    ProjectSprintComparisonDTO compareProjectSprints(Integer projectId, LocalDate from, LocalDate to);
}