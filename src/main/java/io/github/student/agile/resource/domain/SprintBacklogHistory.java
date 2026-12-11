package io.github.student.agile.resource.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.SequenceGenerator;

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
@AllArgsConstructor
@NoArgsConstructor
public class SprintBacklogHistory extends Auditable implements Serializable {
    @Id
    @Column(name = "HistoryID")
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "backlog_seq_gen")
    @SequenceGenerator(name = "backlog_seq_gen", sequenceName = "sprintbackloghistory_seq")
    private Integer id;

    @Column(columnDefinition = "")
    private ZonedDateTime startDate;
    private ZonedDateTime endDate;

    @ManyToOne
    @JoinColumn(name = "SprintID", nullable = false)
    private Sprint sprint;
    @ManyToOne
    @JoinColumn(name = "IssueID", nullable = false)
    private Issue issue;

    //istnieja na potrzeby JPQL
    @Column(name="SprintID", insertable = false, updatable = false)
    private Integer sprintId;
    @Column(name="IssueID", insertable = false, updatable = false)
    private Integer issueId;

}
