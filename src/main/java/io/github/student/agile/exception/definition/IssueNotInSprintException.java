package io.github.student.agile.exception.definition;

import static io.github.student.agile.exception.dictionary.ExceptionMessages.ISSUE_NOT_IN_SPRINT;

public class IssueNotInSprintException extends IllegalStateException {

    public IssueNotInSprintException() {
        super(ISSUE_NOT_IN_SPRINT);
    }
}
