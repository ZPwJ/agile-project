package io.github.student.agile.sprint;

import io.github.student.agile.common.Auditable;
import io.github.student.agile.issue.Issue;
import io.github.student.agile.project.Project;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.io.Serializable;
import java.time.ZonedDateTime;
import java.util.Set;

@Getter
@Setter
@Builder
@Entity
@AllArgsConstructor
@NoArgsConstructor
public class Sprint extends Auditable implements Serializable {

    @Id
    @Column(name = "SprintID")
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "sprint_seq_gen")
    @SequenceGenerator(name = "sprint_seq_gen", sequenceName = "sprint_seq")
    private Integer id;

    @NotNull
    private String name;

    private ZonedDateTime startDate;
    private ZonedDateTime endDate;
    private ZonedDateTime closedAt;

    @ManyToOne
    @JoinColumn(name = "ProjectID", nullable = false)
    private Project project;

    @OneToMany(mappedBy = "sprint")
    private Set<Issue> sprintIssues;

    private Boolean active;

    private String sprintGoal;

    private Boolean isDone;
}
