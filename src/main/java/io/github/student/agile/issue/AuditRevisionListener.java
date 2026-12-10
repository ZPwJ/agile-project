package io.github.student.agile.issue;

import org.hibernate.envers.RevisionListener;

class AuditRevisionListener implements RevisionListener {

    @Override
    public void newRevision(Object revisionEntity) {
        AuditRevisionEntity rev = (AuditRevisionEntity) revisionEntity;
        rev.setChangedAt(AuditRevisionEntity.nextTimestamp());
    }
}