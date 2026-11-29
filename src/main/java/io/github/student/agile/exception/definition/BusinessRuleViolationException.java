package io.github.student.agile.exception.definition;

/**
 * Thrown when an operation conflicts with the current state of a resource. Mapped to HTTP 409.
 */
public class BusinessRuleViolationException extends RuntimeException {

    public BusinessRuleViolationException(String message) {
        super(message);
    }
}
