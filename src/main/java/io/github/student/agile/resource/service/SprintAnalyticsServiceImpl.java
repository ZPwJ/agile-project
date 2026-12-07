package io.github.student.agile.resource.service;

import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.domain.SprintBacklogHistory;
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
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

import static io.github.student.agile.exception.dictionary.ExceptionMessages.SPRINT_DOES_NOT_EXISTS;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SprintAnalyticsServiceImpl implements SprintAnalyticsService {

    private static final String DEFAULT_UNIT = "STORY_POINTS";

    private final SprintRepository sprintRepository;
    private final IssueRepository issueRepository;
    private final SprintHistoryService sprintHistoryService;

    @Override
    public BurndownChartDTO getBurndownChart(Integer sprintId) {
        Sprint sprint = sprintRepository.findById(sprintId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, SPRINT_DOES_NOT_EXISTS));

        if (sprint.getStartDate() == null) {
            int initialScope = issueRepository.findAllBySprint(sprint).stream()
                    .mapToInt(this::safeEstimation)
                    .sum();
            return new BurndownChartDTO(
                    sprint.getId(),
                    sprint.getName(),
                    DEFAULT_UNIT,
                    initialScope,
                    Collections.emptyList()
            );
        }

        ZoneId zone = sprint.getStartDate().getZone();
        LocalDate startDate = sprint.getStartDate().toLocalDate();
        LocalDate endDate = resolveEndDate(sprint, startDate);

        List<BurndownPointDTO> points = new ArrayList<>();
        int initialScope = 0;

        for (LocalDate day = startDate; !day.isAfter(endDate); day = day.plusDays(1)) {
            List<Issue> issuesOnDay = getIssuesOnDay(sprint.getId(), day, zone);
            int scopeOnDay = sumEstimation(issuesOnDay);
            int completedOnDay = sumCompletedOnOrBefore(issuesOnDay, day);

            if (day.equals(startDate)) {
                initialScope = scopeOnDay;
            }

            int remaining = Math.max(0, scopeOnDay - completedOnDay);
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

        if (sprint.getStartDate() == null) {
            return new BurnupChartDTO(
                    sprint.getId(),
                    sprint.getName(),
                    DEFAULT_UNIT,
                    Collections.emptyList()
            );
        }

        ZoneId zone = sprint.getStartDate().getZone();
        LocalDate startDate = sprint.getStartDate().toLocalDate();
        LocalDate endDate = resolveEndDate(sprint, startDate);

        List<BurnupPointDTO> points = new ArrayList<>();

        for (LocalDate day = startDate; !day.isAfter(endDate); day = day.plusDays(1)) {
            List<Issue> issuesOnDay = getIssuesOnDay(sprint.getId(), day, zone);
            int totalScope = sumEstimation(issuesOnDay);
            int completed = sumCompletedOnOrBefore(issuesOnDay, day);
            points.add(new BurnupPointDTO(day, completed, totalScope));
        }

        return new BurnupChartDTO(
                sprint.getId(),
                sprint.getName(),
                DEFAULT_UNIT,
                points
        );
    }

    private List<Issue> getIssuesOnDay(Integer sprintId, LocalDate day, ZoneId zone) {
        ZonedDateTime endOfDay = day.atTime(LocalTime.MAX).atZone(zone);
        return sprintHistoryService.getIssuesForSprint(sprintId, endOfDay).stream()
                .map(SprintBacklogHistory::getIssue)
                .filter(Objects::nonNull)
                .toList();
    }

    private int sumEstimation(List<Issue> issues) {
        return issues.stream()
                .mapToInt(this::safeEstimation)
                .sum();
    }

    private int sumCompletedOnOrBefore(List<Issue> issues, LocalDate day) {
        return issues.stream()
                .filter(this::isDone)
                .filter(issue -> {
                    LocalDate completionDate = resolveCompletionDate(issue);
                    return completionDate != null && !completionDate.isAfter(day);
                })
                .mapToInt(this::safeEstimation)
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
        if (issue.getDoneDate() != null) {
            return issue.getDoneDate().toLocalDate();
        }
        if (issue.getLastModifiedDate() != null) {
            return issue.getLastModifiedDate()
                    .toInstant()
                    .atZone(ZoneId.systemDefault())
                    .toLocalDate();
        }
        return null;
    }

    private LocalDate resolveEndDate(Sprint sprint, LocalDate startDate) {
        LocalDate endDate = sprint.getEndDate() != null
                ? sprint.getEndDate().toLocalDate()
                : LocalDate.now();
        return endDate.isBefore(startDate) ? startDate : endDate;
    }
}