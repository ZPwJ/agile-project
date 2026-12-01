package io.github.student.agile.exception.definition;

import static io.github.student.agile.exception.dictionary.ExceptionMessages.FINISHED_SPRINT_IS_READ_ONLY;

public class FinishedSprintModificationException extends IllegalStateException {

    public FinishedSprintModificationException() {
        super(FINISHED_SPRINT_IS_READ_ONLY);
    }
}
