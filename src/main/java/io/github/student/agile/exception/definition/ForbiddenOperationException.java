package io.github.student.agile.exception.definition;

/** Current user is not allowed to perform the operation. Mapped to HTTP 403. */
public class ForbiddenOperationException extends RuntimeException {

    public ForbiddenOperationException(String message) {
        super(message);
    }
}
