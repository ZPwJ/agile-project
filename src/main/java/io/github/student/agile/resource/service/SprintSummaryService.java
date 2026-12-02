package io.github.student.agile.resource.service;

import io.github.student.agile.resource.dto.SprintSummaryDTO;

import java.util.List;

public interface SprintSummaryService {

    List<SprintSummaryDTO> getProjectSprintsSummary(Integer projectID);
}
