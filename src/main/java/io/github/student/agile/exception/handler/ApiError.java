package io.github.student.agile.exception.handler;

import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;

import java.time.Instant;

/**
 * Body of every API error response. The fields match the default Spring Boot error body,
 * so clients see the same structure for errors handled here and for errors handled by Spring Boot.
 *
 * @param timestamp moment the error was produced (ISO-8601, UTC)
 * @param status    HTTP status code
 * @param error     HTTP reason phrase, e.g. "Not Found"
 * @param message   readable description of the error, without internal details
 * @param path      request path
 */
public record ApiError(Instant timestamp, int status, String error, String message, String path) {

    public static ApiError of(HttpStatusCode status, String message, String path) {
        HttpStatus resolved = HttpStatus.resolve(status.value());
        String error = resolved != null ? resolved.getReasonPhrase() : String.valueOf(status.value());
        return new ApiError(Instant.now(), status.value(), error, message, path);
    }
}
