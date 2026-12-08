package io.github.student.agile.resource.repository;

import io.github.student.agile.resource.domain.BurndownPoint;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BurndownPointRepository extends JpaRepository<BurndownPoint, Long> {

    List<BurndownPoint> findAllBySprintIdOrderByTimestampAscIdAsc(Integer sprintId);

    Optional<BurndownPoint> findFirstBySprintIdOrderByTimestampDescIdDesc(Integer sprintId);
}