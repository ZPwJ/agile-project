package io.github.student.agile.resource.service;

import io.github.student.agile.exception.definition.InvalidDateRangeException;
import io.github.student.agile.exception.definition.ProjectNotFoundException;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.domain.SprintMetrics;
import io.github.student.agile.resource.dto.SprintSummaryDTO;
import io.github.student.agile.resource.mapper.SprintSummaryDTOMapper;
import io.github.student.agile.resource.repository.ProjectRepository;
import io.github.student.agile.resource.repository.SprintRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.ZonedDateTime;
import java.util.List;
import java.util.Map;

@Service
@Transactional
@RequiredArgsConstructor
public class SprintSummaryServiceImpl implements SprintSummaryService {

    private final ProjectRepository projectRepository;
    private final SprintRepository sprintRepository;
    private final SprintMetricsService sprintMetricsService;
    private final SprintSummaryDTOMapper sprintSummaryDTOMapper;

    @Override
    public List<SprintSummaryDTO> getProjectSprintsSummary(Integer projectID) {
        return getProjectSprintsSummary(projectID, null, null);
    }

    @Override
    public List<SprintSummaryDTO> getProjectSprintsSummary(Integer projectID, ZonedDateTime from, ZonedDateTime to) {
        requireValidRange(from, to);
        if (!projectRepository.existsById(projectID)) {
            throw new ProjectNotFoundException();
        }
        List<Sprint> sprints = sprintRepository.findAllWithIssuesByProjectIdOverlapping(projectID, from, to);
        Map<Integer, SprintMetrics> metricsBySprintId = sprintMetricsService.calculateAll(sprints);
        return sprints.stream()
                .map(sprint -> sprintSummaryDTOMapper.map(sprint, metricsBySprintId.get(sprint.getId())))
                .toList();
    }

    private static void requireValidRange(ZonedDateTime from, ZonedDateTime to) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new InvalidDateRangeException();
        }
    }
}
