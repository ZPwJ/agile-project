package io.github.student.agile.resource.service;

import io.github.student.agile.exception.definition.SprintNotFoundException;
import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.Sprint;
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

import static io.github.student.agile.resource.domain.dictionary.SprintIssueEventType.SCOPE_AT_START;
import static java.util.stream.Collectors.partitioningBy;

@Service
@Transactional
@RequiredArgsConstructor
public class SprintMetricsServiceImpl implements SprintMetricsService {

    private final SprintRepository sprintRepository;
    private final SprintIssueEventRepository sprintIssueEventRepository;
    private final SprintReportDTOMapper sprintReportDTOMapper;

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
                sumStoryPoints(completed),
                sumStoryPoints(uncompleted));
    }

    @Override
    public SprintReportDTO getSprintReport(Integer sprintID) {
        Sprint sprint = sprintRepository.findById(sprintID)
                .orElseThrow(SprintNotFoundException::new);
        return sprintReportDTOMapper.map(
                sprint,
                calculate(sprint.getSprintIssues()),
                initialIssueCount(sprint).orElse(null));
    }

    private Optional<Integer> initialIssueCount(Sprint sprint) {
        return Optional.ofNullable(sprint.getStartedAt())
                .map(startedAt -> Math.toIntExact(
                        sprintIssueEventRepository.countBySprintIdAndType(sprint.getId(), SCOPE_AT_START)))
                .filter(count -> count > 0);
    }

    private static int sumStoryPoints(Collection<Issue> issues) {
        return issues.stream()
                .mapToInt(Issue::storyPoints)
                .sum();
    }
}
