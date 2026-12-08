package io.github.student.agile.resource.service;

import io.github.student.agile.resource.dto.SprintSummaryDTO;

import java.time.ZonedDateTime;
import java.util.List;

public interface SprintSummaryService {

    List<SprintSummaryDTO> getProjectSprintsSummary(Integer projectID);

    List<SprintSummaryDTO> getProjectSprintsSummary(Integer projectID, ZonedDateTime from, ZonedDateTime to);
}
