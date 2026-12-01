package io.github.student.agile.resource.mapper;

import io.github.student.agile.resource.domain.BurndownPoint;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.dto.BurndownDTO;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class BurndownDTOMapper {

    public BurndownDTO map(Sprint sprint, List<BurndownPoint> points) {
        return BurndownDTO.builder()
                .sprintId(sprint.getId())
                .unit("estimationPoints")
                .historyAvailable(sprint.getBurndownStartedAt() != null)
                .points(points.stream()
                        .map(point -> BurndownDTO.Point.builder()
                                .timestamp(point.getTimestamp())
                                .remaining(point.getRemaining())
                                .build())
                        .toList())
                .build();
    }
}