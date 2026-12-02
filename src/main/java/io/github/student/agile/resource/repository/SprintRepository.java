package io.github.student.agile.resource.repository;

import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.domain.Sprint;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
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

    /**
     * @return started (active or completed) sprints of the project in a stable order:
     * by actual start time, then by identifier; sprints without a recorded start come last
     */
    @Query("""
            select s from Sprint s
            where s.project = :project and (s.active = true or s.isDone = true)
            order by s.startedAt asc nulls last, s.id asc""")
    List<Sprint> findStartedByProjectOrdered(@Param("project") Project project);

    // The locks below serialize changes of one sprint. Take them before reading the sprint or its issues.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Sprint s where s.id = :id")
    Optional<Sprint> findByIdForUpdate(@Param("id") Integer id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Sprint> findWithLockByActiveAndProject(Boolean active, Project project);
}
