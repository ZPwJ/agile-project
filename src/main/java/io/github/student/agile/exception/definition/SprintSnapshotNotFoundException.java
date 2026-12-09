package io.github.student.agile.exception.definition;

import static io.github.student.agile.exception.dictionary.ExceptionMessages.SPRINT_SNAPSHOT_NOT_FOUND;

public class SprintSnapshotNotFoundException extends RuntimeException {

    public SprintSnapshotNotFoundException() {
        super(SPRINT_SNAPSHOT_NOT_FOUND);
    }
}

