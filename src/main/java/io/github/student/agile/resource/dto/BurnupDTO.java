package io.github.student.agile.resource.dto;

import java.util.List;

public record BurnupDTO(Integer sprintID, String unit, boolean historyAvailable,
                        List<BurnupPointDTO> points) {
}
