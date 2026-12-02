package io.github.student.agile.resource.service;

import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.SprintMetrics;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.List;
import java.util.Map;

import static java.util.stream.Collectors.partitioningBy;

@Service
public class SprintMetricsServiceImpl implements SprintMetricsService {

    @Override
    public SprintMetrics calculate(Collection<Issue> issues) {
        Map<Boolean, List<Issue>> issuesByCompletion = issues.stream()
                .collect(partitioningBy(Issue::isDone));
        List<Issue> completed = issuesByCompletion.get(true);
        List<Issue> uncompleted = issuesByCompletion.get(false);
        return new SprintMetrics(
                completed.size(),
                uncompleted.size(),
                sumStoryPoints(issues),
                sumStoryPoints(completed));
    }

    private static int sumStoryPoints(Collection<Issue> issues) {
        return issues.stream()
                .mapToInt(Issue::storyPoints)
                .sum();
    }
}
