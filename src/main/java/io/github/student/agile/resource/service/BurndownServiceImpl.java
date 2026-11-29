package io.github.student.agile.resource.service;

import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.domain.SprintIssueEvent;
import io.github.student.agile.resource.dto.BurndownDTO;
import io.github.student.agile.resource.dto.BurndownPointDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

import static io.github.student.agile.resource.domain.dictionary.SprintIssueEventType.COMMITTED;
import static io.github.student.agile.resource.service.SprintReportServiceImpl.STORY_POINTS;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class BurndownServiceImpl implements BurndownService {

    private final SprintReportAccess sprintReportAccess;
    private final SprintEventReader eventReader;
    private final SprintMetricsService metricsService;
    private final Clock clock;

    @Override
    public BurndownDTO getBurndown(Integer sprintID) {
        // Capture the active cutoff before reading a sprint that may be stopped concurrently.
        Instant asOf = clock.instant();
        Sprint sprint = sprintReportAccess.requireStartedSprint(sprintID);
        Instant start = sprint.getStartedAt();
        Instant end = Boolean.TRUE.equals(sprint.getIsDone()) ? sprint.getEndedAt() : asOf;
        if (start == null || end == null || end.isBefore(start)) {
            return unavailable(sprintID);
        }

        List<SprintIssueEvent> events = eventReader.findBySprintIDs(List.of(sprintID)).stream()
                .filter(event -> !event.getOccurredAt().isBefore(start) && !event.getOccurredAt().isAfter(end))
                .toList();
        boolean lateCommitment = events.stream()
                .anyMatch(event -> event.getType() == COMMITTED && event.getOccurredAt().isAfter(start));
        if (lateCommitment) {
            return unavailable(sprintID);
        }

        List<SprintIssueEvent> opening = events.stream()
                .filter(event -> event.getType() == COMMITTED)
                .toList();
        Long initialPoints = metricsService.calculate(opening).uncompletedPoints();
        if (initialPoints == null) {
            return unavailable(sprintID);
        }

        List<Instant> cutoffs = dailyCutoffs(start, end);
        List<SprintMetrics> snapshots = metricsService.calculateAt(events, cutoffs);
        List<BurndownPointDTO> points = new ArrayList<>();
        points.add(new BurndownPointDTO(start, initialPoints));
        for (int index = 0; index < cutoffs.size(); index++) {
            Instant cutoff = cutoffs.get(index);
            Long remainingPoints = snapshots.get(index).uncompletedPoints();
            if (remainingPoints == null) {
                // The missing scope entry may predate every point calculated so far.
                return unavailable(sprintID);
            }
            points.add(new BurndownPointDTO(cutoff, remainingPoints));
        }
        return new BurndownDTO(sprintID, STORY_POINTS, true, List.copyOf(points));
    }

    private BurndownDTO unavailable(Integer sprintID) {
        return new BurndownDTO(sprintID, STORY_POINTS, false, List.of());
    }

    private List<Instant> dailyCutoffs(Instant start, Instant end) {
        List<Instant> cutoffs = new ArrayList<>();
        Instant dayEnd = start.truncatedTo(ChronoUnit.DAYS).plus(1, ChronoUnit.DAYS).minusNanos(1);
        while (dayEnd.isBefore(end)) {
            cutoffs.add(dayEnd);
            dayEnd = dayEnd.plus(1, ChronoUnit.DAYS);
        }
        cutoffs.add(end);
        return cutoffs;
    }
}
