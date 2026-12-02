package io.github.student.agile.resource.repository;

import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.domain.Sprint;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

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
            order by sprint.startDate asc nulls last, sprint.id asc
            """)
    List<Sprint> findAllWithIssuesByProjectId(@Param("projectId") Integer projectId);
}
