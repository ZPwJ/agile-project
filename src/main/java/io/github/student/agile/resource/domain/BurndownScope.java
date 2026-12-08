package io.github.student.agile.resource.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

@Getter
@Setter
@Builder
@Entity
@AllArgsConstructor
@NoArgsConstructor
@Table(uniqueConstraints = @UniqueConstraint(columnNames = {"sprint_id", "issue_id"}))
public class BurndownScope {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "burndown_scope_seq_gen")
    @SequenceGenerator(name = "burndown_scope_seq_gen", sequenceName = "burndown_scope_seq")
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "sprint_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Sprint sprint;

    @Column(name = "issue_id", nullable = false)
    private Integer issueId;

    @Column(nullable = false)
    private Integer estimation;

    @Column(nullable = false)
    private boolean doneAtStart;
}