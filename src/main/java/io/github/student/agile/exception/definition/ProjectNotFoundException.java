package io.github.student.agile.exception.definition;

import static io.github.student.agile.exception.dictionary.ExceptionMessages.PROJECT_DOES_NOT_EXISTS;

public class ProjectNotFoundException extends RuntimeException {

    public ProjectNotFoundException() {
        super(PROJECT_DOES_NOT_EXISTS);
    }
}
