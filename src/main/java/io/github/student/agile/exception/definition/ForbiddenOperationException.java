package io.github.student.agile.exception.definition;

/**
 * Thrown when the current user may not perform the operation. Mapped to HTTP 403.
 */
public class ForbiddenOperationException extends RuntimeException {

    public ForbiddenOperationException(String message) {
        super(message);
    }
}
