package io.github.student.agile.analytics.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Getter
@Setter
@Builder
@Entity
@Table(
        name = "sprint_event",
        indexes = {
                @Index(name = "idx_sprint_event_sprint_id", columnList = "sprint_id"),
                @Index(name = "idx_sprint_event_sprint_order", columnList = "sprint_id, occurred_at, sprint_event_id")
        }
)
@AllArgsConstructor
@NoArgsConstructor
public class SprintEvent {

    @Id
    @Column(name = "sprint_event_id")
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "sprint_event_seq_gen")
    @SequenceGenerator(name = "sprint_event_seq_gen", sequenceName = "sprint_event_seq", allocationSize = 1)
    private Integer id;

    @Column(name = "sprint_id", nullable = false)
    private Integer sprintId;

    @Column(name = "issue_id", nullable = false)
    private Integer issueId;

    @Enumerated(EnumType.STRING)
    @Column(name = "event_type", nullable = false, length = 32)
    private SprintEventType type;

    @Column(name = "estimation")
    private Integer estimation;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;
}