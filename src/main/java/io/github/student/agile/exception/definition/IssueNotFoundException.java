package io.github.student.agile.exception.definition;

import static io.github.student.agile.exception.dictionary.ExceptionMessages.ISSUE_DOES_NOT_EXISTS;

public class IssueNotFoundException extends RuntimeException {

    public IssueNotFoundException() {
        super(ISSUE_DOES_NOT_EXISTS);
    }
}
