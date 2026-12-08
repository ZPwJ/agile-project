package io.github.student.agile.exception.definition;

/**
 * The current user is not allowed to perform the operation (e.g. editing another user's comment). Mapped to HTTP 403.
 */
public class ForbiddenOperationException extends RuntimeException {

    public ForbiddenOperationException(String message) {
        super(message);
    }
}
