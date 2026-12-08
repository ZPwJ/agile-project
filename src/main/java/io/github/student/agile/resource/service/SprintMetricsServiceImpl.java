package io.github.student.agile.resource.service;

import io.github.student.agile.exception.definition.SprintNotFoundException;
import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.domain.SprintIssueEvent;
import io.github.student.agile.resource.domain.SprintMetrics;
import io.github.student.agile.resource.dto.SprintReportDTO;
import io.github.student.agile.resource.mapper.SprintReportDTOMapper;
import io.github.student.agile.resource.repository.SprintIssueEventRepository;
import io.github.student.agile.resource.repository.SprintRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static io.github.student.agile.resource.domain.dictionary.SprintIssueEventType.COMPLETED;
import static io.github.student.agile.resource.domain.dictionary.SprintIssueEventType.REMOVED;
import static io.github.student.agile.resource.domain.dictionary.SprintIssueEventType.SCOPE_AT_START;
import static java.util.function.Function.identity;
import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.mapping;
import static java.util.stream.Collectors.partitioningBy;
import static java.util.stream.Collectors.toList;
import static java.util.stream.Collectors.toMap;

@Service
@Transactional
@RequiredArgsConstructor
public class SprintMetricsServiceImpl implements SprintMetricsService {

    private final SprintRepository sprintRepository;
    private final SprintIssueEventRepository sprintIssueEventRepository;
    private final SprintReportDTOMapper sprintReportDTOMapper;

    @Override
    public SprintMetrics calculate(Collection<Issue> issues) {
        Map<Boolean, List<Integer>> storyPointsByCompletion = issues.stream()
                .collect(partitioningBy(Issue::isDone, mapping(Issue::storyPoints, toList())));
        return metricsOf(storyPointsByCompletion);
    }

    @Override
    public SprintMetrics calculate(Sprint sprint) {
        return sprint.isFinished()
                ? calculateFromEvents(sprintIssueEventRepository.findAllBySprintIdOrderByOccurredAtAscIdAsc(sprint.getId()))
                : calculate(sprint.getSprintIssues());
    }

    @Override
    public Map<Integer, SprintMetrics> calculateAll(Collection<Sprint> sprints) {
        Map<Integer, List<SprintIssueEvent>> eventsBySprintId = eventsOfFinished(sprints);
        return sprints.stream().collect(toMap(
                Sprint::getId,
                sprint -> sprint.isFinished()
                        ? calculateFromEvents(eventsBySprintId.getOrDefault(sprint.getId(), List.of()))
                        : calculate(sprint.getSprintIssues())));
    }

    @Override
    public SprintReportDTO getSprintReport(Integer sprintID) {
        Sprint sprint = sprintRepository.findById(sprintID)
                .orElseThrow(SprintNotFoundException::new);
        return sprintReportDTOMapper.map(
                sprint,
                calculate(sprint),
                initialIssueCount(sprint).orElse(null));
    }

    private Optional<Integer> initialIssueCount(Sprint sprint) {
        return Optional.ofNullable(sprint.getStartedAt())
                .map(startedAt -> Math.toIntExact(
                        sprintIssueEventRepository.countBySprintIdAndType(sprint.getId(), SCOPE_AT_START)))
                .filter(count -> count > 0);
    }

    private Map<Integer, List<SprintIssueEvent>> eventsOfFinished(Collection<Sprint> sprints) {
        List<Integer> finishedSprintIds = sprints.stream()
                .filter(Sprint::isFinished)
                .map(Sprint::getId)
                .toList();
        return finishedSprintIds.isEmpty()
                ? Map.of()
                : sprintIssueEventRepository.findAllBySprintIdInOrderByOccurredAtAscIdAsc(finishedSprintIds).stream()
                        .collect(groupingBy(SprintIssueEvent::getSprintId));
    }

    private static SprintMetrics calculateFromEvents(List<SprintIssueEvent> eventsInOrder) {
        Map<Boolean, List<Integer>> storyPointsByCompletion = lastEventPerIssue(eventsInOrder).stream()
                .filter(event -> event.getType() != REMOVED)
                .collect(partitioningBy(
                        event -> event.getType() == COMPLETED,
                        mapping(SprintMetricsServiceImpl::storyPoints, toList())));
        return metricsOf(storyPointsByCompletion);
    }

    private static Collection<SprintIssueEvent> lastEventPerIssue(List<SprintIssueEvent> eventsInOrder) {
        return eventsInOrder.stream()
                .collect(toMap(SprintIssueEvent::getIssueId, identity(), (earlier, later) -> later))
                .values();
    }

    private static int storyPoints(SprintIssueEvent event) {
        return Optional.ofNullable(event.getEstimation()).orElse(0);
    }

    private static SprintMetrics metricsOf(Map<Boolean, List<Integer>> storyPointsByCompletion) {
        List<Integer> completed = storyPointsByCompletion.get(true);
        List<Integer> uncompleted = storyPointsByCompletion.get(false);
        int velocity = sum(completed);
        int uncompletedStoryPoints = sum(uncompleted);
        return new SprintMetrics(
                completed.size(),
                uncompleted.size(),
                velocity + uncompletedStoryPoints,
                velocity,
                uncompletedStoryPoints);
    }

    private static int sum(List<Integer> storyPoints) {
        return storyPoints.stream()
                .mapToInt(Integer::intValue)
                .sum();
    }
}
