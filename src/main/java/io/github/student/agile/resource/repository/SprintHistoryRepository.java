package io.github.student.agile.resource.repository;

import io.github.student.agile.resource.domain.SprintBacklogHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.ZonedDateTime;
import java.util.List;

public interface SprintHistoryRepository extends JpaRepository<SprintBacklogHistory, Integer> {
    List<SprintBacklogHistory> findAllBySprintId(Integer sprintId);
    @Query("SELECT h from SprintBacklogHistory h where h.issueId=:issue and h.startDate<=:date and (h.endDate is null or h.endDate>:date)")
    List<SprintBacklogHistory> findAllByIssueIdAndDate(@Param("issue") Integer issueId, @Param("date") ZonedDateTime date);
    boolean existsByIssueIdAndStartDateAfter(Integer issueId, ZonedDateTime date);
    @Query("SELECT h FROM SprintBacklogHistory h where h.sprintId=:sprint and h.startDate<=:date and (h.endDate is null or h.endDate>:date)")
    List<SprintBacklogHistory> findAllBySprintIdAndDate(@Param("sprint") Integer sprintId, @Param("date") ZonedDateTime date);
    void deleteAllByIssueId(Integer issueId);
    void deleteAllBySprintId(Integer sprintId);
}
