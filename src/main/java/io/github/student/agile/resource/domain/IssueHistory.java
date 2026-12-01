package io.github.student.agile.resource.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;
import java.time.ZonedDateTime;

@Getter
@Setter
@Builder
@Entity
@Table(name = "issue_history")
@AllArgsConstructor
@NoArgsConstructor
public class IssueHistory implements Serializable {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "issue_history_seq_gen")
    @SequenceGenerator(name = "issue_history_seq_gen", sequenceName = "issue_history_seq")
    private Integer id;

    @Column(name = "issue_id", nullable = false)
    private Integer issueId;

    @Column(name = "sprint_id")
    private Integer sprintId;

    @Column(name = "status_id")
    private Integer statusId;

    @Column(name = "estimation")
    private Integer estimation;

    @Column(name = "changed_at", nullable = false)
    private ZonedDateTime changedAt;
}