
package io.github.student.agile.analytics.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

import static io.github.student.agile.exception.dictionary.ExceptionMessages.ACTION_NOT_ALLOWED;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.SPRINT_DOES_NOT_EXISTS;

/**
 * Error of the analytics API with the status and code defined in docs/analytics.md, section 4.5.
 */
@Getter
public class AnalyticsException extends RuntimeException {

    private final HttpStatus status;
    private final String code;

    private AnalyticsException(HttpStatus status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public static AnalyticsException sprintNotFound() {
        return new AnalyticsException(HttpStatus.NOT_FOUND, "SPRINT_NOT_FOUND", SPRINT_DOES_NOT_EXISTS);
    }

    public static AnalyticsException projectNotFound() {
        return new AnalyticsException(HttpStatus.NOT_FOUND, "PROJECT_NOT_FOUND", "Project does not exist");
    }

    public static AnalyticsException accessDenied() {
        return new AnalyticsException(HttpStatus.FORBIDDEN, "ACCESS_DENIED", ACTION_NOT_ALLOWED);
    }

    public static AnalyticsException invalidDateRange() {
        return new AnalyticsException(
                HttpStatus.BAD_REQUEST,
                "VALIDATION_ERROR",
                "Parameter 'from' must not be after 'to'"
        );
    }
}
