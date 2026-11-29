package io.github.student.agile.resource.service;

import io.github.student.agile.resource.dto.BurndownDTO;
import io.github.student.agile.resource.dto.BurndownPointDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

import static io.github.student.agile.resource.service.ReportUnits.STORY_POINTS;

@Service
@RequiredArgsConstructor
public class BurndownServiceImpl implements BurndownService {

    private final SprintChartService sprintChartService;

    @Override
    public BurndownDTO getBurndown(Integer sprintID) {
        List<BurndownPointDTO> points = sprintChartService.getPoints(sprintID).stream()
                .map(point -> new BurndownPointDTO(point.timestamp(), point.metrics().uncompletedPoints()))
                .toList();
        return new BurndownDTO(sprintID, STORY_POINTS, !points.isEmpty(), points);
    }
}
