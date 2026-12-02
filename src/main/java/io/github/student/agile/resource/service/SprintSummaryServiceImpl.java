package io.github.student.agile.resource.service;

import io.github.student.agile.exception.definition.ProjectNotFoundException;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.dto.SprintSummaryDTO;
import io.github.student.agile.resource.mapper.SprintSummaryDTOMapper;
import io.github.student.agile.resource.repository.ProjectRepository;
import io.github.student.agile.resource.repository.SprintRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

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
        if (!projectRepository.existsById(projectID)) {
            throw new ProjectNotFoundException();
        }
        return sprintRepository.findAllWithIssuesByProjectId(projectID).stream()
                .map(this::summarize)
                .toList();
    }

    private SprintSummaryDTO summarize(Sprint sprint) {
        return sprintSummaryDTOMapper.map(sprint, sprintMetricsService.calculate(sprint.getSprintIssues()));
    }
}
