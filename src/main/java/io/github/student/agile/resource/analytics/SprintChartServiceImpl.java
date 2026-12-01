package io.github.student.agile.resource.analytics;

import io.github.student.agile.exception.definition.ResourceNotFoundException;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.domain.SprintIssueEvent;
import io.github.student.agile.resource.dto.analytics.BurndownPointDTO;
import io.github.student.agile.resource.dto.analytics.BurnupPointDTO;
import io.github.student.agile.resource.dto.analytics.SprintChartDTO;
import io.github.student.agile.resource.repository.SprintIssueEventRepository;
import io.github.student.agile.resource.repository.SprintRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.function.Function;

import static io.github.student.agile.exception.dictionary.ExceptionMessages.SPRINT_DOES_NOT_EXISTS;

/**
 * Builds chart data with two queries, independent of the number of issues: the sprint and its events
 * (events keep only the issue id, so no {@code Issue} entity is loaded).
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SprintChartServiceImpl implements SprintChartService {

    private final SprintRepository sprintRepository;
    private final SprintIssueEventRepository eventRepository;
    private final SprintChartCalculator chartCalculator;

    @Override
    public SprintChartDTO<BurnupPointDTO> getBurnup(Integer sprintId) {
        return chart(sprintId, BurnupPointDTO::from);
    }

    @Override
    public SprintChartDTO<BurndownPointDTO> getBurndown(Integer sprintId) {
        return chart(sprintId, BurndownPointDTO::from);
    }

    /** Shared by the burnup and burndown endpoints; only the point type differs. */
    private <P> SprintChartDTO<P> chart(Integer sprintId, Function<SprintChartPoint, P> toPoint) {
        Sprint sprint = sprintRepository.findById(sprintId)
                .orElseThrow(() -> new ResourceNotFoundException(SPRINT_DOES_NOT_EXISTS));
        List<SprintIssueEvent> events = eventRepository.findAllBySprintIdOrderByOccurredAtAscIdAsc(sprintId);

        return SprintChartDTO.<P>builder()
                .sprintId(sprint.getId())
                .unit(SprintHistory.UNIT)
                .historyAvailable(SprintHistory.isStartRecorded(events))
                .points(chartCalculator.calculatePoints(sprint, events).stream().map(toPoint).toList())
                .build();
    }
}
