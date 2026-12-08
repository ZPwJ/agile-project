package io.github.student.agile.resource.repository;

import io.github.student.agile.resource.domain.Project;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ProjectRepository extends JpaRepository<Project, Integer> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Project p where p.id = :id")
    Optional<Project> lockById(Integer id);

    boolean existsByNameAndProjectOwner(String projectName, String projectOwner);
    List<Project> findAllByUserIDsContains(String email);
    boolean existsByProjectOwner(String uuid);
}
