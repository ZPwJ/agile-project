package io.github.student.agile.exception.definition;

import static io.github.student.agile.exception.dictionary.ExceptionMessages.ISSUE_PROJECT_MISMATCH;

public class IssueProjectMismatchException extends RuntimeException {

    public IssueProjectMismatchException() {
        super(ISSUE_PROJECT_MISMATCH);
    }
}
