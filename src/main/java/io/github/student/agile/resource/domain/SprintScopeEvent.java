package io.github.student.agile.resource.domain;

import io.github.student.agile.resource.domain.dictionary.SprintScopeEventType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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
public class SprintScopeEvent {

    @Id
    @Column(name = "SprintScopeEventID")
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "sprint_scope_event_seq_gen")
    @SequenceGenerator(name = "sprint_scope_event_seq_gen", sequenceName = "sprint_scope_event_seq")
    private Long id;

    @Column(nullable = false)
    private Integer sprintId;

    @Column(nullable = false)
    private Integer issueId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private SprintScopeEventType type;

    @Column(nullable = false)
    private Integer estimation;

    @Column(nullable = false)
    private ZonedDateTime occurredAt;

    private ZonedDateTime completedAt;

    public static SprintScopeEvent of(Sprint sprint, Issue issue, SprintScopeEventType type, ZonedDateTime occurredAt) {
        return SprintScopeEvent.builder()
                .sprintId(sprint.getId())
                .issueId(issue.getId())
                .type(type)
                .estimation(issue.getEstimation() == null ? 0 : issue.getEstimation())
                .occurredAt(occurredAt)
                .completedAt(issue.getCompletedAt())
                .build();
    }
}
