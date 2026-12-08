package io.github.student.agile.resource.service;

import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.domain.SprintScopeEvent;
import io.github.student.agile.resource.domain.dictionary.SprintScopeEventType;
import io.github.student.agile.resource.dto.BurnupPointDTO;
import io.github.student.agile.resource.dto.SprintBurnupDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
@Transactional
@RequiredArgsConstructor
public class SprintBurnupServiceImpl implements SprintBurnupService {

    private static final String UNIT = "STORY_POINTS";

    private final SprintAnalyticsDataProvider sprintAnalyticsDataProvider;
    private final Clock clock;

    @Override
    public SprintBurnupDTO getSprintBurnup(Integer sprintId) {

        SprintAnalyticsData data = sprintAnalyticsDataProvider.getSprintAnalyticsData(sprintId);

        List<ZonedDateTime> timeline = buildTimeline(data);
        ZonedDateTime sprintEnd = timeline.isEmpty() ? null : timeline.getLast();

        List<BurnupPointDTO> points = timeline.stream()
                .map(moment -> BurnupPointDTO.builder()
                        .timestamp(moment)
                        .completedWork(completedWorkAt(data.issues(), moment, sprintEnd))
                        .build())
                .toList();

        return SprintBurnupDTO.builder()
                .sprintId(data.sprint().getId())
                .unit(UNIT)
                .points(points)
                .build();
    }

    private List<ZonedDateTime> buildTimeline(SprintAnalyticsData data) {

        ZonedDateTime start = resolveStart(data);
        if (start == null) {
            return List.of();
        }
        start = start.withZoneSameInstant(ZoneOffset.UTC);
        ZonedDateTime end = resolveEnd(data.sprint(), start);

        List<ZonedDateTime> moments = new ArrayList<>();
        moments.add(start);

        ZonedDateTime midnight = start.toLocalDate().plusDays(1).atStartOfDay(ZoneOffset.UTC);
        while (midnight.isBefore(end)) {
            moments.add(midnight);
            midnight = midnight.plusDays(1);
        }
        if (end.isAfter(start)) {
            moments.add(end);
        }
        return moments;
    }

    private ZonedDateTime resolveStart(SprintAnalyticsData data) {

        return data.scopeEvents().stream()
                .filter(event -> event.getType() == SprintScopeEventType.START)
                .map(SprintScopeEvent::getOccurredAt)
                .min(ZonedDateTime::compareTo)
                .orElse(data.sprint().getStartDate());
    }

    private ZonedDateTime resolveEnd(Sprint sprint, ZonedDateTime start) {

        boolean finished = Boolean.TRUE.equals(sprint.getIsDone()) && sprint.getEndDate() != null;
        ZonedDateTime end = (finished ? sprint.getEndDate() : ZonedDateTime.now(clock))
                .withZoneSameInstant(ZoneOffset.UTC);
        return end.isBefore(start) ? start : end;
    }

    private int completedWorkAt(List<SprintIssueData> issues, ZonedDateTime moment, ZonedDateTime sprintEnd) {

        return issues.stream()
                .filter(SprintIssueData::completed)
                .filter(issue -> {
                    ZonedDateTime completionTime = issue.completedAt() != null ? issue.completedAt() : sprintEnd;
                    return !completionTime.isAfter(moment);
                })
                .mapToInt(SprintIssueData::estimation)
                .sum();
    }
}