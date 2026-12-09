package io.github.student.agile.resource.repository;

import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.domain.Sprint;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.ZonedDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface SprintRepository extends JpaRepository<Sprint, Integer> {

    Optional<List<Sprint>> findAllByActiveAndIsDoneAndProject(Boolean active, Boolean isDone ,Project project);
    Optional<Sprint> findByActiveAndProject(Boolean active, Project project);
    boolean existsByNameAndProject(String name, Project project);

    @Query("""
            select sprint from Sprint sprint
            left join fetch sprint.sprintIssues issue
            left join fetch issue.issueStatus
            left join fetch issue.comments
            where sprint.project.id = :projectId
              and (cast(:to as ZonedDateTime) is null or coalesce(sprint.startedAt, sprint.startDate) <= :to)
              and (cast(:from as ZonedDateTime) is null or sprint.endedAt is null or sprint.endedAt >= :from)
              and ((cast(:from as ZonedDateTime) is null and cast(:to as ZonedDateTime) is null) or coalesce(sprint.startedAt, sprint.startDate) is not null)
            order by sprint.startDate asc nulls last, sprint.id asc
            """)
    List<Sprint> findAllWithIssuesByProjectIdOverlapping(@Param("projectId") Integer projectId,
                                                         @Param("from") ZonedDateTime from,
                                                         @Param("to") ZonedDateTime to);

    default List<Sprint> findAllWithIssuesByProjectId(Integer projectId) {
        return findAllWithIssuesByProjectIdOverlapping(projectId, null, null);
    }
}
