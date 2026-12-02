package io.github.student.agile.exception.definition;

/**
 * Thrown when request data is invalid. Mapped to HTTP 400.
 */
public class InvalidRequestException extends RuntimeException {

    public InvalidRequestException(String message) {
        super(message);
    }
}
