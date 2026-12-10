package io.github.student.agile.analytics;

import io.github.student.agile.issue.AuditRevisionEntity;
import io.github.student.agile.issue.Issue;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.hibernate.envers.AuditReader;
import org.hibernate.envers.AuditReaderFactory;
import org.hibernate.envers.RevisionType;
import org.hibernate.envers.query.AuditEntity;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
@RequiredArgsConstructor
class EnversSprintHistoryReader implements SprintHistoryReader {

    private final EntityManager entityManager;

    @Override
    public List<IssueSnapshot> load(Integer sprintId) {
        AuditReader auditReader = AuditReaderFactory.get(entityManager);
        @SuppressWarnings("unchecked")
        List<Integer> issueIds = auditReader.createQuery()
                .forRevisionsOfEntity(Issue.class, false, true)
                .addProjection(AuditEntity.id())
                .add(AuditEntity.relatedId("sprint").eq(sprintId))
                .getResultList()
                .stream()
                .map(id -> (Integer) id)
                .distinct()
                .toList();

        if (issueIds.isEmpty()) {
            return List.of();
        }

        @SuppressWarnings("unchecked")
        List<Object[]> rows = auditReader.createQuery()
                .forRevisionsOfEntity(Issue.class, false, true)
                .add(AuditEntity.id().in(issueIds))
                .addOrder(AuditEntity.revisionNumber().asc())
                .getResultList();

        List<IssueSnapshot> snapshots = new ArrayList<>(rows.size());
        for (Object[] row : rows) {
            Issue issue = (Issue) row[0];
            AuditRevisionEntity rev = (AuditRevisionEntity) row[1];
            RevisionType revType = (RevisionType) row[2];

            Integer revSprintId = (revType == RevisionType.DEL || issue.getSprint() == null)
                    ? null
                    : issue.getSprint().getId();
            Integer statusId = issue.getIssueStatus() == null ? null : issue.getIssueStatus().getId();

            snapshots.add(new IssueSnapshot(
                    issue.getId(),
                    revSprintId,
                    statusId,
                    issue.getEstimation(),
                    rev.getChangedAt()
            ));
        }
        return snapshots;
    }
}
