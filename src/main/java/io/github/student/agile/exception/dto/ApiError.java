package io.github.student.agile.exception.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;
import java.util.List;

/**
 * Unified error body returned by every failing API call.
 * Never contains stack traces, exception class names or other internals.
 */
@JsonInclude(JsonInclude.Include.NON_EMPTY)
public record ApiError(
        @JsonFormat(shape = JsonFormat.Shape.STRING) Instant timestamp,
        int status,
        String error,
        String code,
        String message,
        String path,
        List<FieldViolation> details) {

    public record FieldViolation(String field, String message) {
    }
}
