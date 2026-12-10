package io.github.student.agile.analytics;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.List;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
class BurnupDTO {
    private String unit;
    private List<BurnupPointDTO> points;
}