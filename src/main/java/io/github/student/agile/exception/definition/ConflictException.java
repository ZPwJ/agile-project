package io.github.student.agile.exception.definition;

/** Request conflicts with the current state of a resource (duplicate name, already assigned, ...). Mapped to HTTP 409. */
public class ConflictException extends RuntimeException {

    public ConflictException(String message) {
        super(message);
    }
}
