package io.github.student.agile.exception;

public record ApiErrorResponse(
        String error,
        String message,
        int status
) {
}
