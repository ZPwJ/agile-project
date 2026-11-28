package io.github.student.agile.resource.dto;

import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;

import java.time.Instant;

/**
 * Uniform error response returned by every endpoint.
 *
 * @param timestamp moment of the error (ISO-8601, UTC)
 * @param status    HTTP status code
 * @param error     HTTP reason phrase, e.g. {@code Not Found}
 * @param message   human-readable description; never contains a stack trace or internal details
 * @param path      request path
 */
public record ApiErrorDTO(
        Instant timestamp,
        int status,
        String error,
        String message,
        String path
) {

    public static ApiErrorDTO of(HttpStatusCode status, String message, String path) {
        HttpStatus resolved = HttpStatus.resolve(status.value());
        String error = resolved != null ? resolved.getReasonPhrase() : "Error";
        return new ApiErrorDTO(Instant.now(), status.value(), error, message, path);
    }
}
