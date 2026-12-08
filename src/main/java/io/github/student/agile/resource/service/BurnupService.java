package io.github.student.agile.resource.service;

import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.dto.BurnupDTO;
import io.github.student.agile.resource.mapper.BurnupDTOMapper;
import io.github.student.agile.resource.repository.BurndownPointRepository;
import io.github.student.agile.resource.repository.BurndownScopeRepository;
import io.github.student.agile.resource.repository.SprintRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class BurnupService {
    private final SprintRepository sprintRepository;
    private final BurndownPointRepository burndownPointRepository;
    private final BurndownScopeRepository burndownScopeRepository;
    private final BurnupDTOMapper burnupDTOMapper;

    @Transactional(readOnly = true)
    public BurnupDTO getBurnup(Integer sprintId) {
        Sprint sprint = sprintRepository.findById(sprintId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Sprint not found"));
        var points = burndownPointRepository.findAllBySprintIdOrderByTimestampAscIdAsc(sprintId);
        var scope = burndownScopeRepository.findAllBySprintId(sprintId);
        return burnupDTOMapper.map(sprint, scope, points);
    }
}
