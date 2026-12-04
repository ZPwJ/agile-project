package io.github.student.agile.resource.service;

import io.github.student.agile.resource.dto.SprintSummaryDTO;

public interface SprintSummaryService {

    SprintSummaryDTO getSprintSummary(Integer sprintId);
}

