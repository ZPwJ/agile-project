package io.github.student.agile.resource.dto;

import java.util.List;

public record BurndownDTO(Integer sprintID, String unit, boolean historyAvailable,
                          List<BurndownPointDTO> points) {
}
