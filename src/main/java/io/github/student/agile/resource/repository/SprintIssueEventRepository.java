package io.github.student.agile.resource.repository;

import io.github.student.agile.resource.domain.SprintIssueEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface SprintIssueEventRepository extends JpaRepository<SprintIssueEvent, Integer> {

    /**
     * Events of a single sprint in chronological order.
     * Events with equal timestamps are ordered by id, which keeps the result deterministic.
     */
    List<SprintIssueEvent> findAllBySprintIdOrderByOccurredAtAscIdAsc(Integer sprintId);

    /**
     * Events of many sprints in a single query (e.g. for the project sprint comparison),
     * sorted by sprint and chronologically within each sprint.
     */
    List<SprintIssueEvent> findAllBySprintIdInOrderBySprintIdAscOccurredAtAscIdAsc(Collection<Integer> sprintIds);

    /**
     * Deletes the events of all sprints of a project in a single statement.
     * Needed before deleting the project: sprints are removed by cascade from {@code Project},
     * but events are not, so they would block the delete on the foreign key to {@code Sprint}.
     *
     * @return number of deleted events
     */
    @Modifying
    @Query("delete from SprintIssueEvent e where e.sprint.id in "
            + "(select s.id from Sprint s where s.project.id = :projectId)")
    int deleteAllByProjectId(@Param("projectId") Integer projectId);

    /**
     * Deletes the events of a single sprint in a single statement.
     * Needed before deleting the sprint, because events would block the delete on the foreign key to {@code Sprint}.
     *
     * @return number of deleted events
     */
    @Modifying
    @Query("delete from SprintIssueEvent e where e.sprint.id = :sprintId")
    int deleteAllBySprintId(@Param("sprintId") Integer sprintId);
}
