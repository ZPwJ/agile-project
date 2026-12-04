package io.github.student.agile.resource.service;

import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.domain.dictionary.IssueStatusEnum;
import io.github.student.agile.resource.dto.analytics.BurndownChartDTO;
import io.github.student.agile.resource.dto.analytics.BurndownPointDTO;
import io.github.student.agile.resource.dto.analytics.BurnupChartDTO;
import io.github.student.agile.resource.dto.analytics.BurnupPointDTO;
import io.github.student.agile.resource.repository.IssueRepository;
import io.github.student.agile.resource.repository.SprintRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static io.github.student.agile.exception.dictionary.ExceptionMessages.SPRINT_DOES_NOT_EXISTS;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SprintAnalyticsServiceImpl implements SprintAnalyticsService {

    private static final String DEFAULT_UNIT = "STORY_POINTS";

    private final SprintRepository sprintRepository;
    private final IssueRepository issueRepository;

    @Override
    public BurndownChartDTO getBurndownChart(Integer sprintId) {
        Sprint sprint = sprintRepository.findById(sprintId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, SPRINT_DOES_NOT_EXISTS));

        List<Issue> issues = issueRepository.findAllBySprint(sprint);
        int initialScope = issues.stream()
                .mapToInt(this::safeEstimation)
                .sum();

        if (sprint.getStartDate() == null) {
            return new BurndownChartDTO(
                    sprint.getId(),
                    sprint.getName(),
                    DEFAULT_UNIT,
                    initialScope,
                    Collections.emptyList()
            );
        }

        LocalDate startDate = sprint.getStartDate().toLocalDate();
        Map<LocalDate, Integer> completedPointsByDate = groupCompletedPointsByDate(issues);
        LocalDate endDate = resolveEndDate(startDate, completedPointsByDate);

        List<BurndownPointDTO> points = new ArrayList<>();
        int cumulativeCompleted = sumCompletedBefore(completedPointsByDate, startDate);

        for (LocalDate day = startDate; !day.isAfter(endDate); day = day.plusDays(1)) {
            cumulativeCompleted += completedPointsByDate.getOrDefault(day, 0);
            int remaining = Math.max(0, initialScope - cumulativeCompleted);
            points.add(new BurndownPointDTO(day, remaining));
        }

        return new BurndownChartDTO(
                sprint.getId(),
                sprint.getName(),
                DEFAULT_UNIT,
                initialScope,
                points
        );
    }

    @Override
    public BurnupChartDTO getBurnupChart(Integer sprintId) {
        Sprint sprint = sprintRepository.findById(sprintId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, SPRINT_DOES_NOT_EXISTS));

        List<Issue> issues = issueRepository.findAllBySprint(sprint);
        int totalScope = issues.stream()
                .mapToInt(this::safeEstimation)
                .sum();

        if (sprint.getStartDate() == null) {
            return new BurnupChartDTO(
                    sprint.getId(),
                    sprint.getName(),
                    DEFAULT_UNIT,
                    Collections.emptyList()
            );
        }

        LocalDate startDate = sprint.getStartDate().toLocalDate();
        Map<LocalDate, Integer> completedPointsByDate = groupCompletedPointsByDate(issues);
        LocalDate endDate = resolveEndDate(startDate, completedPointsByDate);

        List<BurnupPointDTO> points = new ArrayList<>();
        int cumulativeCompleted = sumCompletedBefore(completedPointsByDate, startDate);

        for (LocalDate day = startDate; !day.isAfter(endDate); day = day.plusDays(1)) {
            cumulativeCompleted += completedPointsByDate.getOrDefault(day, 0);
            points.add(new BurnupPointDTO(day, cumulativeCompleted, totalScope));
        }

        return new BurnupChartDTO(
                sprint.getId(),
                sprint.getName(),
                DEFAULT_UNIT,
                points
        );
    }

    private Map<LocalDate, Integer> groupCompletedPointsByDate(List<Issue> issues) {
        return issues.stream()
                .filter(this::isDone)
                .filter(issue -> resolveCompletionDate(issue) != null)
                .collect(Collectors.groupingBy(
                        this::resolveCompletionDate,
                        Collectors.summingInt(this::safeEstimation)
                ));
    }

    private int sumCompletedBefore(Map<LocalDate, Integer> completedByDate, LocalDate startDate) {
        return completedByDate.entrySet().stream()
                .filter(entry -> entry.getKey().isBefore(startDate))
                .mapToInt(Map.Entry::getValue)
                .sum();
    }

    private int safeEstimation(Issue issue) {
        if (issue.getEstimation() == null || issue.getEstimation() < 0) {
            return 0;
        }
        return issue.getEstimation();
    }

    private boolean isDone(Issue issue) {
        return issue.getIssueStatus() != null
                && IssueStatusEnum.DONE.equals(issue.getIssueStatus().getStatusName());
    }

    private LocalDate resolveCompletionDate(Issue issue) {
        if (issue.getCompletedAt() != null) {
            return issue.getCompletedAt().toLocalDate();
        }
        if (issue.getLastModifiedDate() != null) {
            return issue.getLastModifiedDate()
                    .toInstant()
                    .atZone(ZoneId.systemDefault())
                    .toLocalDate();
        }
        return null;
    }

    private LocalDate resolveEndDate(LocalDate startDate, Map<LocalDate, Integer> completedByDate) {
        LocalDate endDate = LocalDate.now();
        if (endDate.isBefore(startDate)) {
            endDate = startDate;
        }
        for (LocalDate completionDate : completedByDate.keySet()) {
            if (completionDate.isAfter(endDate)) {
                endDate = completionDate;
            }
        }
        return endDate;
    }
}