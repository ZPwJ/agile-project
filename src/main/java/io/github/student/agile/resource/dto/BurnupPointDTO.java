package io.github.student.agile.resource.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BurnupPointDTO {
    private LocalDate date;
    private int completed;
    // null when the sprint has no issue history (scope over time is unknown)
    private Integer totalScope;
}