package io.github.student.agile.resource.service;

import io.github.student.agile.exception.definition.SprintSnapshotNotFoundException;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.domain.SprintIssueSnapshot;
import io.github.student.agile.resource.repository.SprintIssueSnapshotRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class SprintFinalSnapshotReader {

    private final SprintIssueSnapshotRepository sprintIssueSnapshotRepository;

    public List<SprintIssueSnapshot> read(Sprint sprint) {
        List<SprintIssueSnapshot> snapshots = sprintIssueSnapshotRepository
                .findAllBySprintIdOrderByIssueIdAsc(sprint.getId());
        if (snapshots.isEmpty() && sprint.getFinalSnapshotRecordedAt() == null) {
            throw new SprintSnapshotNotFoundException();
        }
        return snapshots;
    }
}
