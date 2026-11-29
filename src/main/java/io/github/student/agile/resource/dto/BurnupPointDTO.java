package io.github.student.agile.resource.dto;

import java.time.Instant;

public record BurnupPointDTO(Instant timestamp, Long completedPoints, Long scopePoints) {
}
