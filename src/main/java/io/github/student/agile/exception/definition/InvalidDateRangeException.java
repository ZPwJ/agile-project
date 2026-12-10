package io.github.student.agile.exception.definition;

import static io.github.student.agile.exception.dictionary.ExceptionMessages.INVALID_DATE_RANGE;

/** Date range is invalid, e.g. the start date is after the end date. Mapped to HTTP 400. */
public class InvalidDateRangeException extends InvalidRequestException {

    public InvalidDateRangeException() {
        super(INVALID_DATE_RANGE);
    }

    public InvalidDateRangeException(String message) {
        super(message);
    }
}
