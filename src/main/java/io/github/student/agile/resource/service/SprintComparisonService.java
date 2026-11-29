package io.github.student.agile.resource.service;

import io.github.student.agile.resource.dto.SprintComparisonDTO;

public interface SprintComparisonService {

    SprintComparisonDTO compare(Integer projectID);
}
