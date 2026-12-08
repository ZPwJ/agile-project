package io.github.student.agile.resource.mapper;

import io.github.student.agile.resource.domain.BurndownPoint;
import io.github.student.agile.resource.domain.BurndownScope;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.dto.BurnupDTO;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class BurnupDTOMapper {

    public BurnupDTO map(Sprint sprint, List<BurndownScope> scope, List<BurndownPoint> points) {
        long totalScope = scope.stream()
                .mapToLong(BurndownScope::getEstimation)
                .reduce(0L, Math::addExact);

        return BurnupDTO.builder()
                .sprintId(sprint.getId())
                .unit("estimationPoints")
                .historyAvailable(sprint.getBurndownStartedAt() != null)
                .scopePolicy("snapshotAtSprintStart")
                .points(points.stream()
                        .map(point -> BurnupDTO.Point.builder()
                                .timestamp(point.getTimestamp())
                                .completed(Math.subtractExact(totalScope, point.getRemaining()))
                                .totalScope(totalScope)
                                .build())
                        .toList())
                .build();
    }
}
