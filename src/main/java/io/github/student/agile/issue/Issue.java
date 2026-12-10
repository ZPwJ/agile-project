package io.github.student.agile.issue;

import io.github.student.agile.comment.Comment;
import io.github.student.agile.common.Auditable;
import io.github.student.agile.dictionary.IssuePriority;
import io.github.student.agile.dictionary.IssueStatus;
import io.github.student.agile.dictionary.IssueType;
import io.github.student.agile.sprint.Sprint;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.SequenceGenerator;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.envers.AuditOverride;
import org.hibernate.envers.Audited;
import org.hibernate.envers.NotAudited;
import org.hibernate.envers.RelationTargetAuditMode;

import java.io.Serializable;
import java.util.HashSet;
import java.util.Set;

@Getter
@Setter
@Builder
@Entity
@AllArgsConstructor
@NoArgsConstructor
@Audited
@AuditOverride(forClass = Auditable.class, isAudited = false)
public class Issue extends Auditable implements Serializable {

    @Id
    @Column(name = "IssueID")
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "issue_seq_gen")
    @SequenceGenerator(name = "issue_seq_gen", sequenceName = "issue_seq")
    private Integer id;

    @NotAudited
    private String name;

    @NotAudited
    private String description;

    @Embedded
    private Estimation estimation;

    @NotAudited
    private String reporterID;

    @NotAudited
    private String assigneeID;

    @NotAudited
    private Integer projectID;

    @NotAudited
    @Builder.Default
    @OneToMany(cascade = CascadeType.ALL, fetch = FetchType.EAGER)
    private Set<Comment> comments = new HashSet<>();

    @Audited(targetAuditMode = RelationTargetAuditMode.NOT_AUDITED)
    @ManyToOne
    @JoinColumn(name = "SprintID")
    private Sprint sprint;

    @Audited(targetAuditMode = RelationTargetAuditMode.NOT_AUDITED)
    @ManyToOne
    @JoinColumn(name = "Issue_StatusID")
    private IssueStatus issueStatus;

    @NotAudited
    @ManyToOne
    @JoinColumn(name = "Issue_TypeID")
    private IssueType issueType;

    @NotAudited
    @ManyToOne
    @JoinColumn(name = "Issue_PriorityID")
    private IssuePriority issuePriority;
}