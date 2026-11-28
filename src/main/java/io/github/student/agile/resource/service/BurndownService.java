package io.github.student.agile.resource.service;

import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.dto.BurndownDTO;
import io.github.student.agile.resource.repository.BurndownPointRepository;
import io.github.student.agile.resource.repository.SprintRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class BurndownService {

    private final SprintRepository sprintRepository;
    private final BurndownPointRepository pointRepository;

    @Transactional(readOnly = true)
    public BurndownDTO getBurndown(Integer sprintId) {
        Sprint sprint = sprintRepository.findById(sprintId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Sprint not found"));
        var points = pointRepository.findAllBySprintIdOrderByTimestampAscIdAsc(sprintId).stream()
                .map(point -> new BurndownDTO.Point(point.getTimestamp(), point.getRemaining()))
                .toList();
        return new BurndownDTO(sprintId, "estimationPoints", sprint.getBurndownStartedAt() != null, points);
    }
}