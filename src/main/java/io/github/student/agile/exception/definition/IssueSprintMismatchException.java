package io.github.student.agile.exception.definition;

import static io.github.student.agile.exception.dictionary.ExceptionMessages.ISSUE_SPRINT_MISMATCH;

public class IssueSprintMismatchException extends RuntimeException {

    public IssueSprintMismatchException() {
        super(ISSUE_SPRINT_MISMATCH);
    }
}
