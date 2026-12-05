package io.github.student.agile.analytics.repository;

import io.github.student.agile.resource.domain.Issue;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface SprintIssueTotalsRepository extends Repository<Issue, Integer> {

    /**
     * Totals of the issues currently assigned to the sprints, in a single query. A missing or negative
     * estimation counts as 0 points, a missing status as not completed. Sprints without issues have no row.
     */
    @Query("""
            select i.sprint.id as sprintId,
                   count(i.id) as issueCount,
                   sum(case when s.id = :doneStatusId then 1 else 0 end) as completedCount,
                   sum(case when i.estimation > 0 then i.estimation else 0 end) as totalPoints,
                   sum(case when s.id = :doneStatusId and i.estimation > 0 then i.estimation else 0 end)
                       as completedPoints
            from Issue i
            left join i.issueStatus s
            where i.sprint.id in :sprintIds
            group by i.sprint.id
            """)
    List<SprintIssueTotals> findTotalsBySprintIds(
            @Param("sprintIds") Collection<Integer> sprintIds,
            @Param("doneStatusId") Integer doneStatusId);
}
