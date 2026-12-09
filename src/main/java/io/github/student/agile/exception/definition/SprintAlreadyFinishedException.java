package io.github.student.agile.exception.definition;

import static io.github.student.agile.exception.dictionary.ExceptionMessages.SPRINT_ALREADY_FINISHED;

public class SprintAlreadyFinishedException extends RuntimeException {

    public SprintAlreadyFinishedException() {
        super(SPRINT_ALREADY_FINISHED);
    }
}
