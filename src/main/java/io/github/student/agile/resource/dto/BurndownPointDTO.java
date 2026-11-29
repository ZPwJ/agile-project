package io.github.student.agile.resource.dto;

import java.time.Instant;

public record BurndownPointDTO(Instant timestamp, Long remainingPoints) {
}
