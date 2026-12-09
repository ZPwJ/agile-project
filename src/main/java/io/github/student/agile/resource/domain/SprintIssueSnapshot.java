package io.github.student.agile.resource.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.SequenceGenerator;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.ZonedDateTime;

@Getter
@Setter
@Builder
@Entity
@NoArgsConstructor
@AllArgsConstructor
public class SprintIssueSnapshot {

    @Id
    @Column(name = "SprintIssueSnapshotID")
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "sprint_issue_snapshot_seq_gen")
    @SequenceGenerator(name = "sprint_issue_snapshot_seq_gen", sequenceName = "sprint_issue_snapshot_seq")
    private Long id;

    @Column(nullable = false)
    private Integer sprintId;

    @Column(nullable = false)
    private Integer issueId;

    private String issueName;

    private Integer estimation;

    @Column(nullable = false)
    private Boolean completed;

    private String statusName;

    private ZonedDateTime completedAt;

    @Column(nullable = false)
    private ZonedDateTime snapshotDate;
}

