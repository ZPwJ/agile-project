package io.github.student.agile.exception.definition;

import static io.github.student.agile.exception.dictionary.ExceptionMessages.SPRINT_DOES_NOT_EXISTS;

public class SprintNotFoundException extends RuntimeException {

    public SprintNotFoundException() {
        super(SPRINT_DOES_NOT_EXISTS);
    }
}
