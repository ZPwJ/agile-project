package io.github.student.agile.exception.handler;

import io.swagger.v3.oas.annotations.media.Schema;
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
@Schema(description = "Standard API error response")
public record ApiError(
        @Schema(description = "Time of the error in UTC")
        Instant timestamp,
        @Schema(description = "HTTP status code", example = "400")
        int status,
        @Schema(description = "HTTP reason phrase", example = "Bad Request")
        String error,
        @Schema(description = "Readable reason for rejecting the request")
        String message,
        @Schema(description = "Request path")
        String path) {

    public static ApiError of(HttpStatusCode status, String message, String path) {
        HttpStatus resolved = HttpStatus.resolve(status.value());
        String error = resolved != null ? resolved.getReasonPhrase() : String.valueOf(status.value());
        return new ApiError(Instant.now(), status.value(), error, message, path);
    }
}
