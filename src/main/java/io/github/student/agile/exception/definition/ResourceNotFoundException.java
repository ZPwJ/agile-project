package io.github.student.agile.exception.definition;

/** Requested resource (project, sprint, issue, ...) does not exist. Mapped to HTTP 404. */
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String message) {
        super(message);
    }
}
