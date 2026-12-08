package io.github.student.agile.resource.mapper;

import io.github.student.agile.resource.domain.SprintChart;
import io.github.student.agile.resource.domain.SprintChartPoint;
import io.github.student.agile.resource.dto.BurndownChartDTO;
import io.github.student.agile.resource.dto.BurndownPointDTO;
import io.github.student.agile.resource.dto.BurnupChartDTO;
import io.github.student.agile.resource.dto.BurnupPointDTO;
import org.springframework.stereotype.Component;

import static io.github.student.agile.resource.domain.dictionary.ChartUnit.STORY_POINTS;

@Component
public class SprintChartDTOMapper {

    public BurndownChartDTO toBurndownChart(SprintChart chart) {
        return new BurndownChartDTO(
                chart.sprintId(),
                STORY_POINTS,
                chart.isHistoryAvailable(),
                chart.points().stream().map(SprintChartDTOMapper::toBurndownPoint).toList());
    }

    public BurnupChartDTO toBurnupChart(SprintChart chart) {
        return new BurnupChartDTO(
                chart.sprintId(),
                STORY_POINTS,
                chart.isHistoryAvailable(),
                chart.points().stream().map(SprintChartDTOMapper::toBurnupPoint).toList());
    }

    private static BurndownPointDTO toBurndownPoint(SprintChartPoint point) {
        return new BurndownPointDTO(point.date(), point.remaining());
    }

    private static BurnupPointDTO toBurnupPoint(SprintChartPoint point) {
        return new BurnupPointDTO(point.date(), point.completed(), point.totalScope());
    }
}
