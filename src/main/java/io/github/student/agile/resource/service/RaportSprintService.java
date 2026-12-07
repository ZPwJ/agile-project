package io.github.student.agile.resource.service;


import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.dto.SprintRaportDTO;
import io.github.student.agile.resource.mapper.SprintRaportDTOMapper;
import io.github.student.agile.resource.repository.IssueRepository;
import io.github.student.agile.resource.repository.ProjectRepository;
import io.github.student.agile.resource.repository.SprintRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.List;

@Service
@Transactional
@RequiredArgsConstructor
public class RaportSprintService {

    private final SprintRepository sprintRepository;
    private final IssueRepository issueRepository;
    private final SprintRaportDTOMapper sprintraportDTOMapper;
    private final ProjectRepository projectRepository;

    private Integer countIssuesBySprintId(Integer sprintId){
        return issueRepository.countIssuesBySprint_Id(sprintId);
    }

    private Integer countIssuesDoneBySprintId(Integer sprintId){
        return issueRepository.countIssuesDoneBySprint_Id(sprintId);
    }

    private Integer countIssuesNotDoneBySprintId(Integer sprintId){
        return countIssuesBySprintId(sprintId) - countIssuesDoneBySprintId(sprintId);
    }

    public Integer sumVelocityIssuesDoneBySprint_Id(Integer sprintId){
        return issueRepository.sumVelocityIssuesDoneBySprint_Id(sprintId);
    }

    public Integer sumVelocityIssuesNotDoneBySprint_Id(Integer sprintId){
        return issueRepository.sumVelocityIssuesNotDoneBySprint_Id(sprintId);
    }

    public SprintRaportDTO getRaport(Integer sprintId){
        Sprint sprint = sprintRepository.findSprintById(sprintId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Sprint not found"));

        return mapSprintRaport(sprint);
    }

    public List<SprintRaportDTO> getProjectRaport(
            Integer projectId,
            LocalDate startDateFrom,
            LocalDate startDateTo
    ) {
        if (projectId == null || projectId <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "projectId must be a positive integer");
        }
        if (startDateFrom != null && startDateTo != null && startDateFrom.isAfter(startDateTo)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "startDateFrom must be on or before startDateTo"
            );
        }

        projectRepository.findById(projectId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Project not found"));

        return sprintRepository.findAllByProjectIdInReportOrder(
                        projectId,
                        startDateFrom == null ? null : startDateFrom.atStartOfDay(ZoneOffset.UTC),
                        startDateTo == null ? null : startDateTo.atTime(LocalTime.MAX).atZone(ZoneOffset.UTC)
                ).stream()
                .map(this::mapSprintRaport)
                .toList();
    }

    private SprintRaportDTO mapSprintRaport(Sprint sprint) {
        Integer sprintId = sprint.getId();
        return sprintraportDTOMapper.map(
                sprint,
                countIssuesBySprintId(sprintId),
                countIssuesDoneBySprintId(sprintId),
                countIssuesNotDoneBySprintId(sprintId),
                sumVelocityIssuesDoneBySprint_Id(sprintId),
                sumVelocityIssuesNotDoneBySprint_Id(sprintId)
        );
    }
}
