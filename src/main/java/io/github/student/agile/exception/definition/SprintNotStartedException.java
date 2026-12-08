package io.github.student.agile.exception.definition;

import static io.github.student.agile.exception.dictionary.ExceptionMessages.SPRINT_NOT_STARTED;

public class SprintNotStartedException extends RuntimeException {

    public SprintNotStartedException() {
        super(SPRINT_NOT_STARTED);
    }
}
