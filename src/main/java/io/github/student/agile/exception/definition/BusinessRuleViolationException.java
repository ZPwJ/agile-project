package io.github.student.agile.exception.definition;

/** Request is well-formed but breaks a domain rule (e.g. status flow, empty sprint). Mapped to HTTP 422. */
public class BusinessRuleViolationException extends RuntimeException {

    public BusinessRuleViolationException(String message) {
        super(message);
    }
}
