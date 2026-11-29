package io.github.student.agile.resource.service;

import io.github.student.agile.resource.dto.BurnupDTO;
import io.github.student.agile.resource.dto.BurnupPointDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

import static io.github.student.agile.resource.service.ReportUnits.STORY_POINTS;

@Service
@RequiredArgsConstructor
public class BurnupServiceImpl implements BurnupService {

    private final SprintChartService sprintChartService;

    @Override
    public BurnupDTO getBurnup(Integer sprintID) {
        List<BurnupPointDTO> points = sprintChartService.getPoints(sprintID).stream()
                .map(point -> {
                    SprintMetrics metrics = point.metrics();
                    return new BurnupPointDTO(point.timestamp(), metrics.velocity(),
                            metrics.velocity() + metrics.uncompletedPoints());
                })
                .toList();
        return new BurnupDTO(sprintID, STORY_POINTS, !points.isEmpty(), points);
    }
}
