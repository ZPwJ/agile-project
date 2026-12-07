package io.github.student.agile.resource.repository;

import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.domain.Sprint;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.time.ZonedDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface SprintRepository extends JpaRepository<Sprint, Integer> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Sprint s where s.id = :id")
    Optional<Sprint> lockById(Integer id);

    @Query("select s.project.id from Sprint s where s.id = :id")
    Optional<Integer> findProjectIdById(Integer id);

    Optional<List<Sprint>> findAllByActiveAndIsDoneAndProject(Boolean active, Boolean isDone ,Project project);
    Optional<Sprint> findByActiveAndProject(Boolean active, Project project);
    boolean existsByNameAndProject(String name, Project project);

    @Query("""
        select s
        from Sprint s
        where s.project.id = :projectId
          and (:startDateFrom is null or s.startDate >= :startDateFrom)
          and (:startDateTo is null or s.startDate <= :startDateTo)
        order by case when s.startDate is null then 1 else 0 end, s.startDate, s.id
        """)
    List<Sprint> findAllByProjectIdInReportOrder(
            Integer projectId,
            ZonedDateTime startDateFrom,
            ZonedDateTime startDateTo
    );

    Optional<Sprint> findSprintById(Integer id);
}
