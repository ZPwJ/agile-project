package io.github.student.agile.exception.definition;

/** Request is syntactically or semantically malformed (missing or invalid parameter). Mapped to HTTP 400. */
public class InvalidRequestException extends RuntimeException {

    public InvalidRequestException(String message) {
        super(message);
    }
}
