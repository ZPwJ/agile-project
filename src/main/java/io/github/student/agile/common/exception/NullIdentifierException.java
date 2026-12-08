package io.github.student.agile.common.exception;

import static io.github.student.agile.common.exception.ExceptionMessages.NULL_IDENTIFIER;

public class NullIdentifierException extends IllegalArgumentException {

    public NullIdentifierException() {
        super(NULL_IDENTIFIER);
    }
}
