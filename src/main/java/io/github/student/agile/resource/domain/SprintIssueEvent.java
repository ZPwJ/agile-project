package io.github.student.agile.resource.domain;

import io.github.student.agile.resource.domain.dictionary.SprintIssueEventType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.SequenceGenerator;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.ZonedDateTime;

@Getter
@Builder
@Entity
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SprintIssueEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "sprint_issue_event_seq_gen")
    @SequenceGenerator(name = "sprint_issue_event_seq_gen", sequenceName = "sprint_issue_event_seq")
    private Integer id;

    @Column(nullable = false)
    private Integer sprintId;

    @Column(nullable = false)
    private Integer issueId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SprintIssueEventType type;

    private Integer estimation;

    @Column(nullable = false)
    private ZonedDateTime occurredAt;
}
