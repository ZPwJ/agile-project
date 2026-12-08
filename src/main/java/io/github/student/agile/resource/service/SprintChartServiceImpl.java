package io.github.student.agile.resource.service;

import io.github.student.agile.exception.definition.SprintNotFoundException;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.domain.SprintChart;
import io.github.student.agile.resource.domain.SprintChartPoint;
import io.github.student.agile.resource.domain.SprintIssueEvent;
import io.github.student.agile.resource.dto.BurndownChartDTO;
import io.github.student.agile.resource.dto.BurnupChartDTO;
import io.github.student.agile.resource.mapper.SprintChartDTOMapper;
import io.github.student.agile.resource.repository.SprintIssueEventRepository;
import io.github.student.agile.resource.repository.SprintRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Optional;

import static io.github.student.agile.resource.domain.dictionary.SprintIssueEventType.SCOPE_AT_START;
import static io.github.student.agile.resource.service.SprintChartCalculator.calculateDailyPoints;

@Service
@RequiredArgsConstructor
public class SprintChartServiceImpl implements SprintChartService {

    private final SprintRepository sprintRepository;
    private final SprintIssueEventRepository sprintIssueEventRepository;
    private final SprintChartDTOMapper sprintChartDTOMapper;
    private final Clock clock;

    @Override
    public BurndownChartDTO getBurndownChart(Integer sprintId) {
        return sprintChartDTOMapper.toBurndownChart(chartOf(sprintId));
    }

    @Override
    public BurnupChartDTO getBurnupChart(Integer sprintId) {
        return sprintChartDTOMapper.toBurnupChart(chartOf(sprintId));
    }

    private SprintChart chartOf(Integer sprintId) {
        Sprint sprint = sprintRepository.findById(sprintId)
                .orElseThrow(SprintNotFoundException::new);
        List<SprintIssueEvent> events = sprintIssueEventRepository.findAllBySprintIdOrderByOccurredAtAscIdAsc(sprintId);
        return new SprintChart(sprintId, hasScopeAtStart(events), pointsOf(sprint, events));
    }

    private static boolean hasScopeAtStart(List<SprintIssueEvent> events) {
        return events.stream().anyMatch(event -> event.getType() == SCOPE_AT_START);
    }

    private List<SprintChartPoint> pointsOf(Sprint sprint, List<SprintIssueEvent> events) {
        if (sprint.getStartedAt() == null) {
            return List.of();
        }
        return calculateDailyPoints(events, dayOf(sprint.getStartedAt()), lastDayOf(sprint));
    }

    private LocalDate lastDayOf(Sprint sprint) {
        return Optional.ofNullable(sprint.getEndedAt())
                .map(SprintChartServiceImpl::dayOf)
                .orElseGet(() -> LocalDate.now(clock.withZone(ZoneOffset.UTC)));
    }

    private static LocalDate dayOf(ZonedDateTime moment) {
        return moment.withZoneSameInstant(ZoneOffset.UTC).toLocalDate();
    }
}
